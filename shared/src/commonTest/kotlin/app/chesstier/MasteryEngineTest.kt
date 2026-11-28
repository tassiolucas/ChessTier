package app.chesstier

import kotlin.random.Random
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.Intent
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeEvent
import app.chesstier.knowledge.KnowledgeProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.KnowledgeTree
import app.chesstier.knowledge.MasteryEngine
import app.chesstier.knowledge.Tier
import app.chesstier.memory.CoachMemory
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun move(ply: Int, vararg concepts: Concept, quality: MoveQuality = MoveQuality.GOOD, player: Boolean = true, missed: List<Concept> = emptyList()) =
    MoveInsight(
        ply, if (ply % 2 == 1) Side.WHITE else Side.BLACK, player, PieceType.KNIGHT, "c3", "e4", "Nxe4", quality,
        concepts.map { ConceptHit(it) }, missed.map { ConceptHit(it) }, null, CoachPhase.MIDDLEGAME,
    )

class MasteryEngineTest {
    private val capture = listOf(move(21, Concept.CAPTURES_HANGING))

    @Test
    fun treeIsValid() {
        val ids = KnowledgeTree.nodes.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        KnowledgeTree.nodes.forEach { n ->
            assertTrue(n.prerequisites.all { it in ids }, "pré-requisito inexistente em ${n.id}")
            assertTrue(n.conceptIds.all { Concept.byId(it) != null } && n.masteryRule.opposites.all { Concept.byId(it) != null }, n.id)
            assertTrue(n.lead != null || n.exerciseOnly, "nó sem conceito: ${n.id}")
        }
        assertEquals(KnowledgeTree.VERSION, KnowledgeTree.data.version)
    }

    @Test
    fun threeDifferentGamesMasterLoosePieces() {
        var book = KnowledgeBook()
        val r1 = MasteryEngine.applyGame(book, capture)
        assertTrue(r1.events.any { it is KnowledgeEvent.Presented && it.node.id == "pecas-soltas" })
        assertEquals(KnowledgeState.PRACTICING, r1.book.state("pecas-soltas"))
        book = MasteryEngine.applyGame(r1.book, capture).book
        val r3 = MasteryEngine.applyGame(book, capture)
        assertEquals(KnowledgeState.MASTERED, r3.book.state("pecas-soltas"))
        assertTrue(r3.events.any { it is KnowledgeEvent.Mastered && it.node.id == "pecas-soltas" })
    }

    @Test
    fun farmingInOneGameDoesNotMaster() {
        val farm = (1..10).map { move(20 + 2 * it, Concept.CAPTURES_HANGING) }
        val r = MasteryEngine.applyGame(KnowledgeBook(), farm)
        assertEquals(KnowledgeState.PRACTICING, r.book.state("pecas-soltas"))
        assertEquals(1, r.book.of("pecas-soltas").gamesUsed)
        assertEquals(10, r.book.of("pecas-soltas").uses)
    }

    @Test
    fun hangingYourOwnPiecesInTheSameGameDoesNotCount() {
        val mixed = capture + move(25, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER)
        var book = KnowledgeBook()
        repeat(3) { book = MasteryEngine.applyGame(book, mixed).book }
        assertEquals(KnowledgeState.PRACTICING, book.state("pecas-soltas"))
        assertEquals(0, book.of("pecas-soltas").gamesUsed)
    }

    @Test
    fun opponentMovesAndBadMovesDoNotCount() {
        val r = MasteryEngine.applyGame(KnowledgeBook(), listOf(
            move(22, Concept.CAPTURES_HANGING, player = false),
            move(23, Concept.CAPTURES_HANGING, quality = MoveQuality.MISTAKE),
        ))
        assertEquals(KnowledgeState.LOCKED, r.book.state("pecas-soltas"))
    }

    @Test
    fun prerequisitesGateTheNextKnowledge() {
        // Garfo exige peças soltas dominado.
        val forkGame = listOf(move(21, Concept.FORK))
        assertEquals(KnowledgeState.LOCKED, MasteryEngine.applyGame(KnowledgeBook(), forkGame).book.state("garfo"))
        var book = KnowledgeBook()
        repeat(3) { book = MasteryEngine.applyGame(book, capture).book }
        assertEquals("desenvolvimento", MasteryEngine.nextToPresent(KnowledgeBook())?.id)
        assertEquals(KnowledgeState.PRACTICING, MasteryEngine.applyGame(book, forkGame).book.state("garfo"))
    }

    @Test
    fun avoidanceKnowledgeNeedsConsecutiveCleanGames() {
        val dev = KnowledgeBook(progress = mapOf("desenvolvimento" to KnowledgeProgress("desenvolvimento", KnowledgeState.MASTERED)))
        val clean = openingMoves(Concept.DEVELOPS_MINOR)
        val sloppy = openingMoves(Concept.SAME_PIECE_TWICE)
        var book = MasteryEngine.applyGame(dev, clean).book
        book = MasteryEngine.applyGame(book, clean).book
        book = MasteryEngine.applyGame(book, sloppy).book
        assertEquals(0, book.of("tempo").gamesUsed, "o erro zera a sequência")
        repeat(3) { book = MasteryEngine.applyGame(book, clean).book }
        assertEquals(KnowledgeState.MASTERED, book.state("tempo"))
    }

    private fun openingMoves(vararg first: Concept) =
        (1..5).map { i -> move(2 * i - 1, *(if (i == 1) first else emptyArray())) }

    private fun developmentGame(vararg concepts: Concept) = concepts.mapIndexed { i, c -> move(2 * i + 1, c) }

    private fun masteredAfterThree(game: List<MoveInsight>, node: String, from: KnowledgeBook = KnowledgeBook()): Boolean {
        var book = from
        repeat(3) { book = MasteryEngine.applyGame(book, game).book }
        return book.state(node) == KnowledgeState.MASTERED
    }

    @Test
    fun scholarsMateDoesNotMasterDevelopment() {
        val scholars = developmentGame(Concept.CONTROLS_CENTER, Concept.DEVELOPS_MINOR, Concept.EARLY_QUEEN)
        assertTrue(!masteredAfterThree(scholars, "desenvolvimento"), "dama cedo + só o bispo não é desenvolver")
    }

    @Test
    fun oneDevelopedPieceIsNotEnoughButRealDevelopmentMasters() {
        val thin = developmentGame(Concept.CONTROLS_CENTER, Concept.DEVELOPS_MINOR)
        assertTrue(!masteredAfterThree(thin, "desenvolvimento"))
        val real = developmentGame(Concept.CONTROLS_CENTER, Concept.DEVELOPS_MINOR, Concept.DEVELOPS_MINOR, Concept.DEVELOPS_MINOR)
        assertTrue(masteredAfterThree(real, "desenvolvimento"))
    }

    @Test
    fun avoidanceNeedsAGameWhereTheMistakeWasPossible() {
        val dev = KnowledgeBook(progress = mapOf("desenvolvimento" to KnowledgeProgress("desenvolvimento", KnowledgeState.MASTERED)))
        val shortGame = listOf(move(5, Concept.DEVELOPS_MINOR))
        assertTrue(!masteredAfterThree(shortGame, "tempo", dev))
        assertEquals(KnowledgeState.LOCKED, MasteryEngine.applyGame(dev, shortGame).book.state("tempo"))
        assertTrue(masteredAfterThree(openingMoves(Concept.DEVELOPS_MINOR), "tempo", dev))
    }

    @Test
    fun tierRisesWithMasteredKnowledgeAcrossTracks() {
        fun mastered(vararg ids: String) = KnowledgeBook(progress = ids.associateWith { KnowledgeProgress(it, KnowledgeState.MASTERED) })
        assertEquals(Tier.PAWN, Tier.of(KnowledgeBook()))
        assertEquals(Tier.KNIGHT, Tier.of(mastered("desenvolvimento", "roque")))
        assertEquals(Tier.KNIGHT, Tier.of(mastered("desenvolvimento", "roque", "tempo")), "uma trilha só não passa de Cavalo")
        assertEquals(Tier.BISHOP, Tier.of(mastered("desenvolvimento", "roque", "tempo", "pecas-soltas")))
        val book = mastered("desenvolvimento", "roque", "tempo")
        var r = MasteryEngine.applyGame(book, capture)
        r = MasteryEngine.applyGame(r.book, capture)
        r = MasteryEngine.applyGame(r.book, capture)
        assertTrue(r.events.any { it is KnowledgeEvent.TierUp && it.to == Tier.BISHOP }, "eventos: ${r.events}")
    }

    @Test
    fun knowledgePersistsLocally() = runTest {
        val store = InMemoryKeyValueStore()
        val book = MasteryEngine.applyGame(KnowledgeBook(), capture).book
        LocalProgressRepository(store).saveKnowledge(book)
        assertEquals(book, LocalProgressRepository(store).getKnowledge())
    }

    @Test
    fun coachIntroducesTheNextKnowledgeAtStart() {
        val d = CommentaryDirector(CoachVoice(), random = Random(1)).also {
            it.setMemory(CoachMemory(introduce = "Garfo" to Concept.FORK))
        }
        val spec = d.onGameStart(resumed = false)
        assertEquals(Intent.INTRODUCE_KNOWLEDGE, spec.intent)
        assertEquals("Garfo", spec.detail)
        assertEquals(Intent.TIER_UP, d.onTierUp("Cavalo").intent)
        assertEquals(Intent.KNOWLEDGE_MASTERED, d.onMastered(Concept.FORK, "Garfo").intent)
    }
}

package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.KnowledgeTree
import app.chesstier.knowledge.MasteryEngine
import app.chesstier.knowledge.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lote 1 da árvore de conhecimento (#60). Critérios: AC-AUL-29 a AC-AUL-32 (docs/aceite/aulas.md). */
class KnowledgeTreeLote1Test {
    private val nodes = KnowledgeTree.nodes
    private val ids = nodes.map { it.id }

    /** Nós novos do lote 1 (os 13 antigos são os de [OLD]). */
    private val newNodes get() = nodes.filter { it.id !in OLD }

    // ---- Integridade do grafo (plano do CURRICULO.md, passo 2) ----

    @Test fun graphIsIntact_ACAUL29() {
        assertEquals(ids.size, ids.toSet().size, "id repetido")
        nodes.forEach { n ->
            assertTrue(n.prerequisites.all { it in ids }, "pré-requisito inexistente em ${n.id}")
            assertTrue(n.id !in n.prerequisites, "nó que depende de si mesmo: ${n.id}")
            assertTrue((n.conceptIds + n.masteryRule.opposites).all { Concept.byId(it) != null }, "conceito inexistente em ${n.id}")
            assertTrue(n.title.isNotBlank(), "sem título: ${n.id}")
        }
    }

    @Test fun graphHasNoCycle_ACAUL29() {
        val done = mutableSetOf<String>()
        var left = nodes.toList()
        while (left.isNotEmpty()) {
            val ready = left.filter { n -> n.prerequisites.all { it in done } }
            assertTrue(ready.isNotEmpty(), "ciclo entre: ${left.map { it.id }}")
            done += ready.map { it.id }
            left = left - ready.toSet()
        }
    }

    @Test fun fourTracksAreNotEmpty_ACAUL29() {
        Track.entries.forEach { t -> assertTrue(nodes.any { it.track == t }, "trilha vazia: $t") }
    }

    @Test fun lessonIdsAreReservedAndUnique_ACAUL29() {
        val lessons = nodes.map { it.introLessonId }
        assertTrue(lessons.all { Regex("[a-z0-9]+(-[a-z0-9]+)+").matches(it) }, "id de aula fora do padrão: ${lessons.filterNot { Regex("[a-z0-9]+(-[a-z0-9]+)+").matches(it) }}")
        assertEquals(lessons.size, lessons.toSet().size, "id de aula repetido")
    }

    @Test fun everyNodeHasLichessPuzzleThemes_ACAUL29() {
        nodes.forEach { n ->
            assertTrue(n.puzzleThemes.isNotEmpty(), "sem tema de quebra-cabeça: ${n.id}")
            assertTrue(n.puzzleThemes.all { it in LICHESS_THEMES }, "tema desconhecido em ${n.id}: ${n.puzzleThemes}")
        }
    }

    // ---- AC-AUL-29: escopo do lote ----

    @Test fun lote1HasThe37NodesOfThe4Tracks_ACAUL29() {
        assertEquals(40, nodes.size)
        assertEquals(27, newNodes.size)
        assertEquals(OLD, nodes.map { it.id }.filter { it in OLD }.toSet(), "os 13 nós antigos têm de manter o id")
        assertEquals(mapOf(Track.OPENING to 5, Track.TACTICS to 12, Track.STRATEGY to 16, Track.ENDGAME to 7), nodes.groupingBy { it.track }.eachCount())
    }

    // ---- AC-AUL-29: rei-e-peao, Lucena e Philidor têm detector e entram no lote 1 ----

    @Test fun kingPawnLucenaPhilidorEnterLote1WithTheirDetectors_ACAUL29() {
        mapOf(
            "rei-e-peao" to listOf(Concept.KING_IN_FRONT_OF_PAWN, Concept.ROOK_PAWN_DRAW),
            "lucena" to listOf(Concept.LUCENA_BRIDGE),
            "philidor" to listOf(Concept.PHILIDOR_DEFENSE),
        ).forEach { (id, concepts) ->
            val n = assertNotNull(KnowledgeTree.byId(id), "nó $id ausente")
            assertEquals(Track.ENDGAME, n.track, id)
            assertEquals(concepts, n.concepts, "conceitos de $id")
            assertTrue(!n.exerciseOnly, "$id tem detector, não é só exercício")
            assertEquals(concepts.first(), n.lead, "conceito-líder de $id")
        }
    }

    @Test fun lucenaAndPhilidorAreMasteredByTheirOwnDetector_ACAUL29() {
        val peaoPassado = KnowledgeBook(progress = mapOf("peao-passado" to KnowledgeProgress("peao-passado", KnowledgeState.MASTERED)))
        listOf("lucena" to Concept.LUCENA_BRIDGE, "philidor" to Concept.PHILIDOR_DEFENSE).forEach { (id, c) ->
            var book = peaoPassado
            repeat(3) { book = MasteryEngine.applyGame(book, listOf(good(61, c)), now = "t$it").book }
            assertEquals(KnowledgeState.MASTERED, book.state(id), id)
        }
    }

    @Test fun profilaxiaAndKingSafetyDropTheLote2Prerequisite_ACAUL29() {
        // rotina-pensamento é [—] (lote 2): não pode ser pré-requisito de ninguém no lote 1.
        assertNull(KnowledgeTree.byId("rotina-pensamento"))
        assertEquals(emptyList(), KnowledgeTree.byId("profilaxia")!!.prerequisites)
        assertEquals(listOf("roque"), KnowledgeTree.byId("seguranca-do-rei")!!.prerequisites)
    }

    @Test fun nodesWithoutDetectorStayForLote2_ACAUL29() {
        assertEquals(emptyList(), ids.filter { it in LOTE2 }, "nó [—] no lote 1")
    }

    // ---- AC-AUL-31: ideias por abertura vão para a #58 ----

    @Test fun openingIdeasMovedToIssue58_ACAUL31() {
        assertEquals(emptyList(), ids.filter { it in IDEIAS_POR_ABERTURA })
    }

    // ---- AC-AUL-32: maestria 2 na tática, 3 no resto (nós novos) ----

    @Test fun masteryGamesNewNodes_ACAUL32() {
        newNodes.forEach { n ->
            val expected = if (n.track == Track.TACTICS) 2 else 3
            assertEquals(expected, n.masteryRule.gamesToMaster, "gamesToMaster de ${n.id}")
        }
    }

    // ---- AC-AUL-30: praticado só por exercício ----

    @Test fun exerciseOnlyNodesAreTheOnesWithoutDetector_ACAUL30() {
        assertEquals(EXERCISE_ONLY, nodes.filter { it.exerciseOnly }.map { it.id }.toSet())
        // Os que têm conceito (ou oposto) nunca são "só exercício".
        nodes.filter { it.conceptIds.isNotEmpty() || it.masteryRule.opposites.isNotEmpty() }.forEach { assertTrue(!it.exerciseOnly, it.id) }
    }

    @Test fun gamesNeverPresentOrMasterExerciseOnlyNodes_ACAUL30() {
        // 6 partidas inteiras de abertura limpa: antes da correção um nó sem conceito contava como "evitar" e era dominado sozinho.
        var book = KnowledgeBook()
        repeat(6) { book = MasteryEngine.applyGame(book, listOf(good(3, Concept.DEVELOPS_MINOR), good(5), good(7), good(9), good(11), good(13)), now = "t$it").book }
        EXERCISE_ONLY.forEach {
            assertNotNull(KnowledgeTree.byId(it), "nó $it não existe")
            assertEquals(KnowledgeState.LOCKED, book.state(it), "$it mudou de estado sozinho")
        }
    }

    @Test fun presentIgnoresExerciseOnlyNodes_ACAUL30() {
        assertNotNull(KnowledgeTree.byId("desvio"))
        assertEquals(KnowledgeBook(), MasteryEngine.present(KnowledgeBook(), "desvio"))
    }

    @Test fun nextToPresentSkipsExerciseOnlyNodes_ACAUL30() {
        var book = KnowledgeBook()
        val seen = mutableSetOf<String>()
        while (true) {
            val next = MasteryEngine.nextToPresent(book) ?: break
            assertTrue(!next.exerciseOnly, "sugeriu ${next.id}")
            assertTrue(seen.add(next.id), "repetiu ${next.id}")
            book = book.copy(progress = book.progress + (next.id to KnowledgeProgress(next.id, KnowledgeState.MASTERED)))
        }
        assertTrue(seen.isNotEmpty())
    }

    @Test fun exerciseOnlyPrerequisiteDoesNotBlockDependents_ACAUL30() {
        // posto-avancado depende de peca-boa-ma (só exercício) e de estrutura: dominando as que a partida mede, ele libera.
        assertTrue(KnowledgeTree.byId("peca-boa-ma")!!.exerciseOnly)
        val mastered = listOf("desenvolvimento", "estrutura").associateWith { KnowledgeProgress(it, KnowledgeState.MASTERED) }
        val book = KnowledgeBook(progress = mastered)
        val result = MasteryEngine.applyGame(book, listOf(good(21, Concept.KNIGHT_OUTPOST)))
        assertTrue(result.book.state("posto-avancado") != KnowledgeState.LOCKED, "posto-avancado travado por pré-requisito só de exercício")
    }

    @Test fun exerciseOnlyNodesHaveNoLeadConcept_ACAUL30() {
        EXERCISE_ONLY.forEach { assertNull(KnowledgeTree.byId(it)!!.lead, it) }
        nodes.filter { !it.exerciseOnly }.forEach { assertNotNull(it.lead, it.id) }
    }

    private fun good(ply: Int, vararg concepts: Concept) = MoveInsight(
        ply, if (ply % 2 == 1) Side.WHITE else Side.BLACK, true, PieceType.KNIGHT, "g1", "f3", "Nf3", MoveQuality.GOOD,
        concepts.map { ConceptHit(it) }, emptyList(), null, CoachPhase.OPENING,
    )

    private companion object {
        val OLD = setOf(
            "desenvolvimento", "roque", "tempo", "pecas-soltas", "xeque-e-mate", "garfo", "cravada-espeto", "descoberto",
            "coluna-aberta", "estrutura", "trocas", "rei-ativo", "peao-passado",
        )
        /** Nós `[—]` do CURRICULO.md: lote 2 (rei-e-peao, lucena e philidor têm detector e entraram no lote 1). */
        val LOTE2 = setOf(
            "nao-abrir-demais", "ruptura-central", "valor-das-pecas", "mate-em-2", "mate-sufocado", "interferencia", "peca-presa",
            "calcular-lances", "rotina-pensamento", "plano-simples", "mate-dama-rei", "mate-torre-rei", "afogamento",
            "torre-atras-do-peao", "bispo-cavalo",
        )
        val IDEIAS_POR_ABERTURA = setOf("ideias-e4", "ideias-d4", "defesas-contra-e4", "gambito", "armadilhas-abertura")
        /** `[#68]`/`[#69]` ainda sem `Concept` no código. */
        val EXERCISE_ONLY = setOf(
            "contar-atacantes", "mate-corredor", "xeque-duplo", "desvio", "atracao", "sobrecarga",
            "profilaxia", "peca-boa-ma", "bispo-bom-ruim", "quando-trocar", "seguranca-do-rei",
        )
        val LICHESS_THEMES = setOf(
            "opening", "middlegame", "endgame", "advantage", "hangingPiece", "capturingDefender", "mateIn1", "backRankMate", "fork", "pin", "skewer",
            "discoveredAttack", "doubleCheck", "deflection", "attraction", "defensiveMove", "advancedPawn", "pawnEndgame", "rookEndgame", "exposedKing", "kingsideAttack",
        )
    }
}

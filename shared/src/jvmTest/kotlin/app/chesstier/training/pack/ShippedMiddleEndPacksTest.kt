package app.chesstier.training.pack

import app.chesstier.academy.endgames.EndgameJudge
import app.chesstier.academy.endgames.EndgameJudgement
import app.chesstier.chess.ChessGame
import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.EndgameOutcome
import app.chesstier.endgame.EndgameVerdict
import app.chesstier.engine.EngineKind
import app.chesstier.engine.EngineSettings
import app.chesstier.engine.NativeChessEngine
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val trainingDir = File("../composeApp/src/commonMain/composeResources/files/training")

private val middlegameIds = listOf(
    "casa-forte-cavalo", "coluna-aberta-torre", "peao-isolado-atividade",
    "par-de-bispos", "vantagem-de-espaco", "peoes-pendurados", "ataque-de-minoria",
    "ataque-a-base-da-cadeia", "aperto-de-maroczy", "lances-candidatos", "calculo-por-etapas",
)
private val endgameIds = listOf(
    "rei-peao-oposicao", "regra-do-quadrado", "mate-de-torre",
    "mate-de-dama", "mate-de-duas-torres", "casas-chave-peao", "posicao-de-lucena", "dama-contra-peao",
    "posicao-de-philidor", "bispo-errado",
)

/** Result the student keeps in each endgame pack: every pack is a win to convert, except the two drawing defences. */
private val drawingEndgames = setOf("posicao-de-philidor", "bispo-errado")
private fun expectedOutcome(packId: String) = if (packId in drawingEndgames) EndgameOutcome.DRAW else EndgameOutcome.WIN

private fun load(track: String, id: String): TrainingPack =
    assertNotNull(TrainingPackReader.parse(File(trainingDir, "$track/$id.json").readText()), "$track/$id does not parse")

/** Position key without move counters: placement and side to move. */
private fun key(fen: String) = fen.trim().split(Regex("\\s+")).take(2).joinToString(" ")

/** One student move: the position before it, the move and its ply (1-based, same numbering as [TrainingCards]). */
private data class StudentStep(val pack: String, val line: String, val ply: Int, val before: ChessGame, val san: String)

private fun studentSteps(pack: TrainingPack): List<StudentStep> = pack.lines.flatMap { line ->
    val game = ChessGame.fromFen(checkNotNull(line.startFen))
    val studentColor = if (pack.side == PackSide.WHITE) 'w' else 'b'
    buildList {
        line.moves.forEachIndexed { i, m ->
            if (game.sideToMove == studentColor) add(StudentStep(pack.id, line.id, i + 1, game.copy(), m.san))
            check(game.applyMove(checkNotNull(game.parseMove(m.san)) { "illegal ${m.san}" }))
        }
    }
}

class ShippedMiddleEndPacksTest {
    private val middlegame = middlegameIds.map { load("middlegame", it) }
    private val endgames = endgameIds.map { load("endgames", it) }

    @Test fun everyPackPassesTheContentGate() {
        (middlegame + endgames).forEach { assertEquals(emptyList(), TrainingPackCheck.problems(it), it.id) }
    }

    @Test fun packsLiveOnTheirOwnTrack() {
        assertTrue(middlegame.all { it.phase == PackPhase.MIDDLEGAME })
        assertTrue(endgames.all { it.phase == PackPhase.ENDGAME })
    }

    @Test fun everyLineStartsFromAFenAndHasAtLeastThreeExplainedStudentMoves() {
        (middlegame + endgames).forEach { pack ->
            assertTrue(pack.lines.size >= 2, "${pack.id}: needs at least two positions")
            pack.lines.forEach { assertNotNull(it.startFen, "${pack.id}/${it.id}: startFen") }
            val cards = TrainingCards.of(pack)
            assertEquals(studentSteps(pack).size, cards.size, pack.id)
            assertTrue(cards.all { it.why.length >= 20 && !it.plan.isNullOrBlank() && it.tags.isNotEmpty() && !it.reply.isNullOrBlank() }, pack.id)
            pack.lines.forEach { l -> assertTrue(cards.count { it.lineId == l.id } >= 3, "${pack.id}/${l.id}") }
        }
    }

    @Test fun everyPackStartsEachLineFromADifferentPosition() {
        (middlegame + endgames).forEach { pack ->
            val starts = pack.lines.map { key(checkNotNull(it.startFen)) }
            assertEquals(starts.size, starts.toSet().size, "${pack.id}: two lines start from the same position")
        }
    }

    @Test fun noPackRepeatsACard() {
        (middlegame + endgames).forEach { pack ->
            val cards = studentSteps(pack).map { "${key(it.before.fen())} ${it.san}" }
            assertEquals(cards.size, cards.toSet().size, "${pack.id}: same position and move on two cards")
        }
    }

    /** A why that opens with "O cavalo", "A torre"... must be about the piece that moves in that very ply. */
    @Test fun aWhyThatNamesAPieceFirstMatchesThePieceThatMoves() {
        val named = Regex("^(?:O|A)\\s+(cavalo|peão|bispo|torre|dama|rei)\\b", RegexOption.IGNORE_CASE)
        fun pieceOf(san: String): Set<String> = when (san.first()) {
            'N' -> setOf("cavalo")
            'B' -> setOf("bispo")
            'R' -> setOf("torre")
            'Q' -> setOf("dama")
            'K' -> setOf("rei")
            'O' -> setOf("rei", "torre") // castling
            else -> setOf("peão")
        }
        var checked = 0
        (middlegame + endgames).forEach { pack ->
            pack.lines.forEach { line ->
                line.moves.forEachIndexed { i, m ->
                    val first = m.why?.let { named.find(it.trim())?.groupValues?.get(1)?.lowercase() } ?: return@forEachIndexed
                    checked++
                    assertTrue(first in pieceOf(m.san), "${pack.id}/${line.id} ply ${i + 1} ${m.san}: the why opens with \"$first\" but ${pieceOf(m.san)} moves")
                }
            }
        }
        assertTrue(checked > 0, "heuristic matched no why at all")
    }

    @Test fun endgameStudentMovesKeepTheResultAccordingToTheTablebase() = runTest {
        val oracle = object : EndgameOracle {
            override suspend fun probe(fen: String): EndgameVerdict? =
                packTablebase[key(fen)]?.let { EndgameVerdict(EndgameOutcome.valueOf(it)) }
        }
        val judge = EndgameJudge(oracle)
        val steps = endgames.flatMap(::studentSteps)
        assertTrue(steps.size >= 60)
        assertEquals(drawingEndgames, steps.map { it.pack }.toSet().intersect(drawingEndgames), "the drawing packs must be checked too")
        steps.forEach { s ->
            val move = checkNotNull(s.before.parseMove(s.san))
            val expected = expectedOutcome(s.pack)
            assertEquals(EndgameJudgement.Kept(expected), judge.judge(s.before, move), "${s.pack}/${s.line} ply ${s.ply} ${s.san}")
            assertEquals(expected, oracle.probe(s.before.fen())?.outcome, "${s.pack}/${s.line} ply ${s.ply}: position was not $expected")
        }
    }

    @Test fun middlegameStudentMovesAreWithinTheEngineToleranceRecordedAtAuthoring() {
        val steps = middlegame.flatMap(::studentSteps)
        assertEquals(steps.map { "${it.pack}/${it.line}/${it.ply}" }.toSet(), packEngineLoss.keys)
        packEngineLoss.forEach { (at, loss) -> assertTrue(loss <= MAX_LOSS_CP, "$at loses $loss cp") }
    }

    /**
     * Same check against the engine the app ships; runs only where STOCKFISH_PATH points at a Stockfish binary.
     * The engine blocks on a real process, so it runs under [runBlocking]: runTest would fail with UncompletedCoroutinesError.
     */
    @Test fun middlegameStudentMovesAreWithinTheToleranceOnTheLocalEngine() = runBlocking {
        if (System.getenv("STOCKFISH_PATH").isNullOrBlank()) return@runBlocking
        val engine = NativeChessEngine()
        engine.start(EngineSettings(kind = EngineKind.STOCKFISH, elo = 3190, skillLevel = 20))
        try {
            middlegame.flatMap(::studentSteps).forEach { s ->
                val at = "${s.pack}/${s.line} ply ${s.ply} ${s.san}"
                val move = checkNotNull(s.before.parseMove(s.san))
                val before = engine.analyse(s.before, ENGINE_DEPTH)
                val after = s.before.copy().also { check(it.applyMove(move)) }
                // NativeChessEngine only reads "score cp" lines, so a forced mate comes back without a centipawn score.
                // Those steps (mating combinations) are covered by the loss recorded at authoring in packEngineLoss, which does score mates.
                val best = before.scoreCp ?: return@forEach
                if (after.legalMoves().isEmpty()) return@forEach
                val played = -(engine.analyse(after, ENGINE_DEPTH).scoreCp ?: return@forEach)
                assertTrue(best - played <= LIVE_MAX_LOSS_CP, "$at loses ${best - played} cp")
            }
        } finally {
            engine.stop()
        }
    }

    private companion object {
        const val MAX_LOSS_CP = 50
        const val LIVE_MAX_LOSS_CP = 60
        const val ENGINE_DEPTH = 16
    }
}

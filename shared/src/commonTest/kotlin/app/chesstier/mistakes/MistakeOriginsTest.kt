package app.chesstier.mistakes

import app.chesstier.academy.tactics.Glicko2Rating
import app.chesstier.academy.tactics.TacticsRun
import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.puzzle.LessonPosition
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** #569: the mistake of each origin that lives in shared code (game, tactics, opening training) reaches its sink with the right data. */
class MistakeOriginsTest {
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"

    private fun analysis(uci: String, quality: MoveQuality, best: String?): MoveAnalysis {
        val before = ChessGame.fromFen(scholar)
        val move = Move.fromUci(uci)!!
        val after = before.copy().also { it.applyMove(move) }
        return MoveAnalysis(
            ply = 7, fenBefore = scholar, fenAfter = after.fen(), uci = uci, san = before.san(move), mover = Side.WHITE,
            before = PositionAnalysis(scholar, emptyList(), 10), after = PositionAnalysis(after.fen(), emptyList<Line>(), 10),
            winPctBefore = 99.0, winPctAfter = 10.0, quality = quality, bestUci = best, bestSan = best,
        )
    }

    // --- game ---

    @Test
    fun `a blunder in a game becomes a game mistake with the position before it and the best move`() {
        val c = assertNotNull(MistakeCandidate.fromGame(analysis("a2a3", MoveQuality.BLUNDER, "h5f7"), "Sarah"))
        assertEquals(MistakeOrigin.GAME, c.origin)
        assertEquals(scholar, c.fen)
        assertEquals("h5f7", c.bestUci)
        assertEquals("Sarah", c.source)
    }

    @Test
    fun `a mistake counts too, a good move or the best move does not`() {
        assertNotNull(MistakeCandidate.fromGame(analysis("a2a3", MoveQuality.MISTAKE, "h5f7"), "Sarah"))
        assertNull(MistakeCandidate.fromGame(analysis("a2a3", MoveQuality.INACCURACY, "h5f7"), "Sarah"))
        assertNull(MistakeCandidate.fromGame(analysis("a2a3", MoveQuality.GOOD, "h5f7"), "Sarah"))
        assertNull(MistakeCandidate.fromGame(analysis("a2a3", MoveQuality.BLUNDER, null), "Sarah"))
        assertNull(MistakeCandidate.fromGame(analysis("h5f7", MoveQuality.BLUNDER, "h5f7"), "Sarah"))
    }

    // --- tactics ---

    private val fork = LessonPosition("t1", scholar, listOf("h5f7"), 1200, setOf("mateIn1"))

    @Test
    fun `a wrong move in a tactics run reports the position, the right move and the themes`() {
        val seen = mutableListOf<Triple<String, String, Set<String>>>()
        val run = TacticsRun(listOf(fork), Glicko2Rating()) { fen, best, themes -> seen += Triple(fen, best, themes) }
        run.attempt(Move.fromUci("a2a3")!!)
        assertEquals(listOf(Triple(scholar, "h5f7", setOf("mateIn1"))), seen)
    }

    @Test
    fun `a right or illegal move in a tactics run reports nothing`() {
        var calls = 0
        val run = TacticsRun(listOf(fork), Glicko2Rating()) { _, _, _ -> calls++ }
        run.attempt(Move.fromUci("a1a8")!!) // illegal: the screen just asks again
        run.attempt(Move.fromUci("h5f7")!!)
        assertEquals(0, calls)
    }

    // --- opening training ---

    private fun stu(san: String) = PackMove(san, "Porque $san ajuda.", "Plano.", listOf("centro"), "Ele responde.")
    private val pack = TrainingPack(
        1, "t", "Linha", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Por quê.", null),
        listOf(PackLine("p", "Principal", listOf(stu("e4"), PackMove("e5"), stu("Nf3"), PackMove("Nc6"), stu("Bc4")))), eco = "C50",
    )

    @Test
    fun `a wrong move in the opening training reports the position and the line's move`() {
        val seen = mutableListOf<Pair<String, String>>()
        val flow = TrainingFlow(pack, assertNotNull(TrainingSession.of(pack)), onMistake = { fen, uci -> seen += fen to uci }).also { it.start() }
        flow.play("d2", "d4")
        assertEquals(1, seen.size)
        assertEquals("e2e4", seen.single().second)
        assertTrue(seen.single().first.startsWith("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w"))
        assertNotNull(MistakeCandidate.of(MistakeOrigin.OPENING, seen.single().first, seen.single().second, "Linha", "Abertura"))
    }

    @Test
    fun `a right move in the opening training reports nothing`() {
        var calls = 0
        val flow = TrainingFlow(pack, assertNotNull(TrainingSession.of(pack)), onMistake = { _, _ -> calls++ }).also { it.start() }
        flow.play("e2", "e4")
        assertEquals(0, calls)
    }
}

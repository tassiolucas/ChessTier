package app.chesstier

import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.Side
import app.chesstier.analysis.winPercent
import app.chesstier.chess.Move
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.read.MaterialClass
import app.chesstier.coach.read.PositionRead
import app.chesstier.coach.read.WinState
import app.chesstier.coach.threat.Threat
import app.chesstier.insight.Motif
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PositionReadTest {
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private fun read(
        fen: String = start, ply: Int = 30, player: Side = Side.WHITE, before: Double = 50.0, after: Double = 50.0,
        history: List<Double> = emptyList(), lines: List<Line> = emptyList(), threat: Threat? = null,
    ) = PositionRead.of(fen, ply, player, before, after, history, lines, threat)

    @Test fun phaseOpeningUntilPly16() {
        assertEquals(CoachPhase.OPENING, read(ply = 15).phase)
        assertEquals(CoachPhase.MIDDLEGAME, read(ply = 16).phase)
    }

    @Test fun endgameWhenSixOrFewerMinorAndMajorPieces() {
        // 2 damas + 2 torres + 2 cavalos = 6 peças (contando as duas cores)
        assertEquals(CoachPhase.ENDGAME, read(fen = "3qk3/pppp4/8/8/8/8/PPPP4/RN1QK2R w - - 0 40").phase)
        // 7 peças e há damas: meio-jogo
        assertEquals(CoachPhase.MIDDLEGAME, read(fen = "1nbqk3/pppp4/8/8/8/8/PPPP4/RN1QK2R w - - 0 40").phase)
    }

    @Test fun endgameWithoutQueensAndEightOrFewerPieces() {
        assertEquals(CoachPhase.ENDGAME, read(fen = "r1b1k1nr/pppp4/8/8/8/8/PPPP4/R1B1K1NR w - - 0 40").phase)
        assertEquals(CoachPhase.MIDDLEGAME, read(fen = "rnb1k1nr/pppp4/8/8/8/8/PPPP4/RNB1K1NR w - - 0 40").phase)
    }

    @Test fun pawnsAndKingsDoNotCountForPhase() {
        assertEquals(CoachPhase.ENDGAME, read(fen = "4k3/pppppppp/8/8/8/8/PPPPPPPP/4K3 w - - 0 60").phase)
    }

    @Test fun materialIsSignedForThePlayerAndClassified() {
        val queenUp = "4k3/8/8/8/8/8/8/3QK3 w - - 0 50"
        assertEquals(9, read(fen = queenUp).materialPawns)
        assertEquals(MaterialClass.DECISIVE, read(fen = queenUp).materialClass)
        assertEquals(-9, read(fen = queenUp, player = Side.BLACK).materialPawns)
        assertEquals(MaterialClass.EQUAL, read(fen = start).materialClass)
        assertEquals(MaterialClass.CLEAR, read(fen = "4k3/8/8/8/8/8/8/2B1K3 w - - 0 50").materialClass)
    }

    @Test fun materialClassBoundaries() {
        assertEquals(MaterialClass.EQUAL, MaterialClass.of(0))
        assertEquals(MaterialClass.SMALL, MaterialClass.of(1))
        assertEquals(MaterialClass.SMALL, MaterialClass.of(-2))
        assertEquals(MaterialClass.CLEAR, MaterialClass.of(3))
        assertEquals(MaterialClass.CLEAR, MaterialClass.of(4))
        assertEquals(MaterialClass.DECISIVE, MaterialClass.of(-5))
    }

    @Test fun winStateBoundaries() {
        assertEquals(WinState.LOST, WinState.of(10.0))
        assertEquals(WinState.WORSE, WinState.of(30.0))
        assertEquals(WinState.BALANCED, WinState.of(50.0))
        assertEquals(WinState.BETTER, WinState.of(70.0))
        assertEquals(WinState.WINNING, WinState.of(90.0))
    }

    @Test fun swingIsAfterMinusBeforeForThePlayer() {
        val r = read(before = 60.0, after = 35.0)
        assertEquals(-25.0, r.swing, 1e-9)
        assertEquals(35.0, r.winPct, 1e-9)
        assertEquals(WinState.BALANCED, r.state)
    }

    @Test fun flipsCountSideChangesInTheLastTenWithHysteresis() {
        assertEquals(0, read(history = listOf(50.0, 52.0, 48.0, 50.0)).flips)
        assertEquals(3, read(history = listOf(60.0, 40.0, 50.0, 60.0, 30.0)).flips)
        // só os 10 últimos contam
        assertEquals(0, read(history = listOf(60.0, 40.0, 60.0) + List(10) { 70.0 }).flips)
    }

    @Test fun threatKeepsTheMateDistance() {
        val t = Threat("g1", Move.fromUci("a8a1")!!, 9000, true, mateIn = 1)
        assertEquals(1, read(threat = t).threat?.mateIn)
    }

    @Test fun mateInComesFromTheBestLineForThePlayer() {
        assertEquals(3, read(lines = listOf(Line(Eval(mate = 3), listOf("e2e4")))).mateIn)
        assertNull(read(lines = listOf(Line(Eval(mate = -3), listOf("e2e4")))).mateIn)
        assertNull(read(player = Side.BLACK, lines = listOf(Line(Eval(mate = 3), listOf("e2e4")))).mateIn)
    }

    @Test fun availableMotifNeedsAClearBestMoveOrAShortMate() {
        val fen = "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1"
        val best = Line(Eval(cp = 600), listOf("b5c7", "e8d7"))
        val closeSecond = Line(Eval(cp = 560), listOf("e1d2"))
        val farSecond = Line(Eval(cp = -100), listOf("e1d2"))
        assertNull(read(fen = fen, lines = listOf(best, closeSecond)).availableMotif)
        assertEquals(Motif.FORK, read(fen = fen, lines = listOf(best, farSecond)).availableMotif?.motif)
        assertEquals(Motif.MATE_IN_N, read(fen = fen, lines = listOf(Line(Eval(mate = 2), listOf("b5c7")), closeSecond)).availableMotif?.motif)
    }

    @Test fun availableMotifOnlyWhenItIsThePlayersTurn() {
        val fen = "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1"
        val lines = listOf(Line(Eval(cp = 600), listOf("b5c7")), Line(Eval(cp = -100), listOf("e1d2")))
        assertNull(read(fen = fen, player = Side.BLACK, lines = lines).availableMotif)
    }

    @Test fun gapUsesWinPercentOfEachLine() {
        // sanidade da premissa: 600 cp contra -100 cp dá bem mais de 20 pontos
        assert(winPercent(600) - winPercent(-100) >= 20)
    }
}

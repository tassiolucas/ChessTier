package app.chesstier

import app.chesstier.analysis.ClassifierThresholds
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveClassifier
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.winPercent
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.math.nextUp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Fronteiras dos limiares: a perda exata é igual ao limiar → cai na faixa de cima;
 * um limiar um ulp acima → cai na faixa de baixo. Trocar `<` por `<=` (ou `>=` por `>`) quebra estes testes.
 */
class ClassifierBoundaryTest {
    private val fen = ChessGame.STARTING_FEN
    private val after = ChessGame.fromFen(fen).also { it.applyMove(Move("a2", "a3")) }.fen()

    private fun pa(fen: String, vararg lines: Pair<Int, String>) =
        PositionAnalysis(fen, lines.map { Line(Eval(cp = it.first), listOf(it.second)) }, 20)

    /** Lance a2a3 (não é o melhor) que custa uma perda de chance de vitória intermediária. */
    private fun classifyLoss(thresholds: ClassifierThresholds, isBook: Boolean = false) =
        MoveClassifier(thresholds).classify(
            1, fen, "a2a3", pa(fen, 30 to "e2e4"), pa(after, -120 to "e7e5"), isBook = isBook,
        )

    private val loss = classifyLoss(ClassifierThresholds()).winPctLoss

    private fun thresholds(
        excellent: Double = 0.5,
        inaccuracy: Double = 1.0,
        mistake: Double = 2.0,
        blunder: Double = 3.0,
    ) = ClassifierThresholds(excellent, inaccuracy, mistake, blunder)

    @Test
    fun lossIsInTheMiddleOfTheRange() {
        assert(loss > 3.0 && loss < 60.0) { "perda de teste inesperada: $loss" }
    }

    @Test
    fun excellentBoundary() {
        val farUp = 50.0
        assertEquals(MoveQuality.GOOD, classifyLoss(thresholds(excellent = loss, inaccuracy = farUp, mistake = farUp + 1, blunder = farUp + 2)).quality)
        assertEquals(MoveQuality.EXCELLENT, classifyLoss(thresholds(excellent = loss.nextUp(), inaccuracy = farUp, mistake = farUp + 1, blunder = farUp + 2)).quality)
    }

    @Test
    fun inaccuracyBoundary() {
        assertEquals(MoveQuality.INACCURACY, classifyLoss(thresholds(inaccuracy = loss, mistake = 50.0, blunder = 51.0)).quality)
        assertEquals(MoveQuality.GOOD, classifyLoss(thresholds(inaccuracy = loss.nextUp(), mistake = 50.0, blunder = 51.0)).quality)
    }

    @Test
    fun mistakeBoundary() {
        assertEquals(MoveQuality.MISTAKE, classifyLoss(thresholds(mistake = loss, blunder = 51.0)).quality)
        assertEquals(MoveQuality.INACCURACY, classifyLoss(thresholds(mistake = loss.nextUp(), blunder = 51.0)).quality)
    }

    @Test
    fun blunderBoundary() {
        assertEquals(MoveQuality.BLUNDER, classifyLoss(thresholds(blunder = loss)).quality)
        assertEquals(MoveQuality.MISTAKE, classifyLoss(thresholds(blunder = loss.nextUp())).quality)
    }

    @Test
    fun bookMoveStopsBeingBookWhenLossReachesInaccuracy() {
        assertEquals(MoveQuality.INACCURACY, classifyLoss(thresholds(inaccuracy = loss, mistake = 50.0, blunder = 51.0), isBook = true).quality)
        assertEquals(MoveQuality.BOOK, classifyLoss(thresholds(inaccuracy = loss.nextUp(), mistake = 50.0, blunder = 51.0), isBook = true).quality)
    }

    @Test
    fun onlyMoveBoundary() {
        val best = pa(fen, 200 to "d2d4", -100 to "e2e4")
        val gap = winPercent(200) - winPercent(-100)
        val afterBest = ChessGame.fromFen(fen).also { it.applyMove(Move("d2", "d4")) }.fen()
        fun classify(onlyMove: Double) = MoveClassifier(ClassifierThresholds(onlyMove = onlyMove))
            .classify(1, fen, "d2d4", best, pa(afterBest, -200 to "d7d5")).quality
        assertEquals(MoveQuality.ONLY_MOVE, classify(gap))
        assertEquals(MoveQuality.BEST, classify(gap.nextUp()))
    }
}

class EvalAsCpTest {
    @Test
    fun mateZeroIsZeroEvenWithACp() {
        assertEquals(0, Eval(mate = 0).asCp())
        assertEquals(0, Eval(cp = 500, mate = 0).asCp())
    }

    @Test
    fun mateValuesAreSymmetricAndNearerIsBigger() {
        assertEquals(Eval.MATE_CP - 30, Eval(mate = 3).asCp())
        assertEquals(-Eval.MATE_CP + 30, Eval(mate = -3).asCp())
    }

    @Test
    fun noEvalIsZero() {
        assertEquals(0, Eval().asCp())
        assertEquals(-35, Eval(cp = -35).asCp())
    }
}

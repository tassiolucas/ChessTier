package app.chesstier.lessons.firststeps

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** #609: a font/theme change recreates the screen; the lição 1 must come back on the same step. */
class FirstStepsSavedTest {
    private fun roundTrip(f: FirstStepsFlow) = assertNotNull(FirstStepsFlow.restore(f.saved))

    @Test fun theStartPositionStepSurvives() {
        val f = FirstStepsFlow().next().next().dropPiece('P', "a2").dropPiece('p', "a7")
        assertEquals(2, f.step)
        assertEquals(f, roundTrip(f))
    }

    @Test fun aWrongDropHintSurvives() {
        val f = FirstStepsFlow().next().next().dropPiece('P', "e5")
        assertEquals(f, roundTrip(f))
    }

    @Test fun aStarRunMidwaySurvives() {
        var f = FirstStepsFlow(stage = FirstStepsStage.PIECE, pieceIndex = 2, run = StarRun.demo(FirstPiece.entries[2])).next()
        val to = f.run!!.reach.first()
        f = f.tapSquare(to)
        assertEquals(f, roundTrip(f))
    }

    @Test fun theValuesAndCaptureAndTestStagesSurvive() {
        val values = FirstStepsFlow(stage = FirstStepsStage.VALUES).compare(FirstPiece.entries[0]).compare(FirstPiece.entries[1])
        assertEquals(values, roundTrip(values))
        val capture = FirstStepsFlow(stage = FirstStepsStage.CAPTURE).hint().capture("a1", "a2")
        assertEquals(capture, roundTrip(capture))
        val test = FirstStepsFlow().startTest()
        assertEquals(test, roundTrip(test))
    }

    @Test fun unreadableInputGivesNoFlow() {
        assertNull(FirstStepsFlow.restore(""))
        assertNull(FirstStepsFlow.restore("x|y"))
        assertNull(FirstStepsFlow.restore("99|e4|0||-|0|-||0|0|0|0"))
    }
}

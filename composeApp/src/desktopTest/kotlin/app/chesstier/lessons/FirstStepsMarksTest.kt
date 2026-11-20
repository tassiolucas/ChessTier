package app.chesstier.lessons

import app.chesstier.lessons.firststeps.FirstPiece
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.lessons.firststeps.StarRun
import app.chesstier.ui.MarkKind
import app.chesstier.ui.lessons.firststeps.firstStepsMarks
import kotlin.test.Test
import kotlin.test.assertEquals

class FirstStepsMarksTest {
    @Test fun rookDemoLightsItsLinesAndShowsTheStars() {
        val marks = firstStepsMarks(FirstStepsFlow(stage = FirstStepsStage.PIECE, run = StarRun.demo(FirstPiece.ROOK)))
        assertEquals(14, marks.count { it.kind == MarkKind.Lit })
        assertEquals(setOf("a4", "d8"), marks.filter { it.kind == MarkKind.Star }.map { it.square }.toSet())
    }

    @Test fun captureHintsClimb() {
        fun marks(h: Int) = firstStepsMarks(FirstStepsFlow(stage = FirstStepsStage.CAPTURE, hints = h))
        assertEquals(emptyList(), marks(0))
        assertEquals(mapOf("d8" to 9, "b4" to 3, "g4" to 1), marks(1).filter { it.kind == MarkKind.Value }.associate { it.square to it.points })
        val two = marks(2)
        assertEquals(listOf("d5", "d6", "d7"), two.filter { it.kind == MarkKind.Path }.map { it.square })
        assertEquals("d8", two.single { it.kind == MarkKind.Ring }.square)
    }

    @Test fun boardLessonChoosesTheSquareAndTintsItsLines() {
        val marks = firstStepsMarks(FirstStepsFlow(stage = FirstStepsStage.BOARD))
        assertEquals("e4", marks.single { it.kind == MarkKind.Chosen }.square)
        assertEquals(14, marks.count { it.kind == MarkKind.Line })
    }
}

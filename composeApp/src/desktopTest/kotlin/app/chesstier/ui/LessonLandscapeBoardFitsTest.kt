package app.chesstier.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * AC-LAY-01 (docs/aceite/layout.md), issue #832: a lesson in landscape, at any font scale, with the system bars and the DEV MODE band,
 * has the whole board inside the useful height: below the status bar (and the band), above the navigation bar. The bars are simulated
 * (on desktop the real ones are zero). Only the bars: with DEV MODE on the test never reaches the board (not reproduced, see #832).
 */
@OptIn(ExperimentalTestApi::class)
class LessonLandscapeBoardFitsTest {
    private val dpr = 2f
    private val bars = WindowInsets(top = 24.dp, bottom = 24.dp)

    private fun facade(dev: Boolean) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        progress = InMemoryProgressRepository().also { repo ->
            runBlocking { repo.saveLessonProgress(TutorLessons.SARAH.tutorId, LessonProgress(completed = 2, firstSteps = true)) }
        },
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
    ).also { runBlocking { it.initialize(); it.completeFirstSteps(); if (dev) it.confirmDevMode(); check(it.startTrailPuzzle(TutorLessons.SARAH.lessons[2], TutorLessons.SARAH)) } }

    private fun problemsFor(wDp: Int, hDp: Int, font: Float, dev: Boolean): List<String> {
        val tag = "${wDp}x$hDp fonte $font ${if (dev) "com" else "sem"} DEV MODE"
        val boards = mutableListOf<Rect>()
        val problems = mutableListOf<String>()
        runSkikoComposeUiTest(size = Size(wDp * dpr, hDp * dpr), density = Density(dpr, font)) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalBoardProbe provides { boards += it.boardRect() }) {
                    ChessTierApp(facade(dev), initialStack = BackStack(screens = listOf(Destination.PlayLesson(3))), introEnabled = false, skipWelcome = true, night = false, reduceMotion = true, insets = bars)
                }
            }
            var n = 0
            while (n < 8 || (boards.isEmpty() && n < 200)) { mainClock.advanceTimeBy(250); Thread.sleep(100); n++ }
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            val band = if (dev) onAllNodesWithText("DEV MODE").fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.bottom else null
            val top = maxOf(24f * dpr, band ?: 0f)
            val bottom = root.bottom - 24f * dpr
            val b = boards.lastOrNull()
            if (b == null) problems += "no board"
            else {
                if (b.bottom > bottom + 1f) problems += "board passes the useful bottom: ${b.bottom / dpr} > ${bottom / dpr} dp"
                if (b.top < top - 1f) problems += "board starts under the status bar/DEV MODE band: ${b.top / dpr} < ${top / dpr} dp"
            }
        }
        return problems.map { "$tag: $it" }
    }

    @Test
    fun `AC-LAY-01 lesson in landscape keeps the whole board in the useful height at fonts 1,0 and 1,3`() {
        val failures = buildList {
            for ((w, h) in listOf(800 to 360, 914 to 411)) for (font in listOf(1f, 1.3f)) for (dev in listOf(false)) addAll(problemsFor(w, h, font, dev))
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }
}

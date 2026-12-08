package app.chesstier.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asSkiaBitmap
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
 * (on desktop the real ones are zero). #894 (AC-DEV-01): the DEV MODE band reserves its own space, so with it on the board must still start
 * below it, in landscape and in portrait.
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

    private fun textOf(n: androidx.compose.ui.semantics.SemanticsNode): String? =
        if (androidx.compose.ui.semantics.SemanticsProperties.Text in n.config) n.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text } else null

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
            if (dev) {
                val dir = java.io.File("build/screenshots").apply { mkdirs() }
                val png = org.jetbrains.skia.Image.makeFromBitmap(captureToImage().asSkiaBitmap()).encodeToData()!!.bytes
                java.io.File(dir, "dev-band-${wDp}x$hDp-fonte$font.png").writeBytes(png)
            }
            val root = onRoot().fetchSemanticsNode()
            val bandNode = if (dev) onAllNodesWithText("DEV MODE").fetchSemanticsNodes().firstOrNull() else null
            val band = bandNode?.boundsInRoot?.bottom
            if (dev && band == null) problems += "DEV MODE band not shown"
            val top = maxOf(24f * dpr, band ?: 0f)
            val bottom = root.boundsInRoot.bottom - 24f * dpr
            if (band != null) {
                // #894: the band takes its own row; no other node of the screen may start under it.
                fun walk(n: androidx.compose.ui.semantics.SemanticsNode): List<androidx.compose.ui.semantics.SemanticsNode> = listOf(n) + n.children.flatMap(::walk)
                val bandTexts = setOf("DEV MODE", "Desligar")
                val under = walk(root).filter { n ->
                    val text = textOf(n)
                    text != null && text !in bandTexts && n.boundsInRoot.height > 0f && n.boundsInRoot.top < band - 1f
                }
                for (n in under) problems += "content under the DEV MODE band: '${textOf(n)}' top ${n.boundsInRoot.top / dpr} < band bottom ${band / dpr} dp"
            }
            val b = boards.lastOrNull()
            // With DEV MODE on lesson 3 opens already done (no board); the band check above is the proof there.
            if (b == null) { if (!dev) problems += "no board" }
            else {
                if (b.bottom > bottom + 1f) problems += "board passes the useful bottom: ${b.bottom / dpr} > ${bottom / dpr} dp"
                if (b.top < top - 1f) problems += "board starts under the status bar/DEV MODE band: ${b.top / dpr} < ${top / dpr} dp"
            }
        }
        return problems.map { "$tag: $it" }
    }

    @Test
    fun `AC-DEV-01 AC-LAY-01 issue 894 DEV MODE band reserves its space, board starts below it in portrait too`() {
        val failures = buildList { for ((w, h) in listOf(360 to 800, 411 to 914)) for (font in listOf(1f, 1.3f)) addAll(problemsFor(w, h, font, true)) }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun `AC-LAY-01 lesson in landscape keeps the whole board in the useful height at fonts 1,0 and 1,3`() {
        val failures = buildList {
            for ((w, h) in listOf(800 to 360, 914 to 411)) for (font in listOf(1f, 1.3f)) for (dev in listOf(false, true)) addAll(problemsFor(w, h, font, dev))
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }
}

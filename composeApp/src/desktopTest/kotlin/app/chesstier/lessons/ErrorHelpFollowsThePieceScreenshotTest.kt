package app.chesstier.lessons

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.journey.Roster
import app.chesstier.puzzle.LessonPack
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.lessons.PUZZLE_BOARD_TAG
import app.chesstier.ui.readLessonPack
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/**
 * AC-AUL-47 (#968): lesson 2 (knight, king, pawn), king position: a wrong king move shows the king's help, not the
 * knight line ("Quase. Lembre: o cavalo pula em L...", QA of #967).
 */
@OptIn(ExperimentalTestApi::class)
class ErrorHelpFollowsThePieceScreenshotTest {
    private val trail = TutorLessons.SARAH
    private val floor = Roster.all.first { it.id == trail.tutorId }.floor
    private val pack by lazy { runBlocking { readLessonPack(floor) }!! }

    @Test fun ac_aul_47_wrong_king_move_gets_the_king_help() {
        val stop = trail.lessons.first { it.number == 2 }
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1),
            progress = InMemoryProgressRepository().also { runBlocking { it.saveLessonProgress(trail.tutorId, LessonProgress(completed = 1, firstSteps = true)) } },
            puzzleBankLoader = createPuzzleBankLoader(),
            lessonPacks = { f -> pack.takeIf { f == floor }?.let { LessonPack(it.floor, it.ratingBand, it.positions.filter { p -> p.id == "kn-k-2" }) } },
        ).also { runBlocking { it.initialize() } }
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        val out = File("build/screenshots").apply { mkdirs() }
        runScreenTest {
            setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } } }
            mainClock.advanceTimeBy(2_000); waitForIdle()
            val cell = onNodeWithTag(PUZZLE_BOARD_TAG).fetchSemanticsNode().size.width / 8f
            fun at(sq: String) = Offset((sq[0] - 'a' + 0.5f) * cell, (8 - (sq[1] - '0') + 0.5f) * cell) // white at the bottom
            val board = onNodeWithTag(PUZZLE_BOARD_TAG)
            board.performTouchInput { click(at("f5")) }; mainClock.advanceTimeBy(100)
            board.performTouchInput { click(at("e6")) }; mainClock.advanceTimeBy(600); waitForIdle()
            // AC-AUL-48: the second wrong step is the one that used to show "longe demais" (variant 1).
            board.performTouchInput { click(at("f5")) }; mainClock.advanceTimeBy(100)
            board.performTouchInput { click(at("g6")) }; mainClock.advanceTimeBy(600); waitForIdle()
            val knightLine = onAllNodesWithText("Quase. Lembre", substring = true).fetchSemanticsNodes()
            val kingLine = onAllNodesWithText("o rei", substring = true).fetchSemanticsNodes()
            File(out, "ac-aul-47-king-wrong.png").writeBytes(onRoot().captureToImage().asSkiaBitmap().let { org.jetbrains.skia.Image.makeFromBitmap(it) }.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            // AC-AUL-48 (#994): f5→e6 is a one-square step, so the king must not hear "longe demais".
            assertTrue(onAllNodesWithText("longe demais", substring = true).fetchSemanticsNodes().isEmpty(), "a neighbouring square got the 'too far' line")
            assertTrue(knightLine.isEmpty(), "the king position shows the lesson line about all three pieces")
            assertTrue(kingLine.isNotEmpty(), "the king help is not on screen")
        }
    }
}

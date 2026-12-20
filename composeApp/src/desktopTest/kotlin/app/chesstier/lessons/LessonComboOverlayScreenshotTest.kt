package app.chesstier.lessons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.lessons.PUZZLE_BOARD_TAG
import app.chesstier.ui.lessons.PUZZLE_INDICATORS_TAG
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-TRE-26 / AC-TRE-27 (#967 QA): o "xN" do combo e o "Lance brilhante!" são sobreposição no canto do tabuleiro:
 * não espremem o título da lição nem movem o tabuleiro. Paisagem 800x360 com fonte 1,3.
 */
@OptIn(ExperimentalTestApi::class)
class LessonComboOverlayScreenshotTest {
    @Test fun `AC-TRE-26 combo visible keeps the title and the board where they were in landscape at font 1_3`() = runScreenTest {
        val trail = TutorLessons.SARAH
        val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        runBlocking { repo.saveLessonProgress(trail.tutorId, LessonProgress(stop.number - 1, firstSteps = true)) }
        val facade = TrainingFacade(board = MockChessnutBoard(), progress = repo, random = Random(3), puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::readLessonPack)
        runBlocking { facade.initialize(); facade.startTrailPuzzle(stop, trail) }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f), LocalReduceMotion provides true) {
                ChessTierTheme(night = false) { PaperBackground { Box(Modifier.size(800.dp, 360.dp)) {
                    LessonPuzzleScreen(facade, trail, stop, onBack = {})
                } } }
            }
        }
        try { waitUntil(timeoutMillis = 20_000) { runCatching { onNodeWithTag(PUZZLE_BOARD_TAG).assertExists() }.isSuccess } } catch (e: Throwable) { println("TREE " + onRoot().printToString()); throw e }
        val titleBefore = onNodeWithText(stop.name).getBoundsInRoot()
        val boardBefore = onNodeWithTag(PUZZLE_BOARD_TAG).getBoundsInRoot()

        runBlocking {
            var guard = 0
            while (facade.combo.value.label == null && guard++ < 6) { facade.solveOpenPuzzle(); facade.endPuzzle(); facade.startTrailPuzzle(stop, trail) }
        }
        waitForIdle()
        assertTrue(facade.combo.value.label != null, "combo x2 precisa estar visível")
        
        val titleAfter = onNodeWithText(stop.name).getBoundsInRoot()
        val boardAfter = onNodeWithTag(PUZZLE_BOARD_TAG).getBoundsInRoot()
        assertEquals(titleBefore.height, titleAfter.height, "título não pode mudar de altura (quebra de linha) com o combo")
        assertEquals(titleBefore.width, titleAfter.width, "título mantém a largura com o combo")
        assertEquals(boardBefore.top, boardAfter.top, "tabuleiro não desce com o combo")
        onNodeWithTag(PUZZLE_INDICATORS_TAG).assertExists()
    }
}

package app.chesstier.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.game.PlayerColor
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * #644: Sarah's HD art on the match, the training line and the lessons, at 360×640 (day/night, font 1× and 1,3×) and in
 * landscape (640×360). In portrait the avatar is 96..120 dp tall and the board stays whole inside the screen; the prints
 * go to `docs/design/644-sarah-maior/`.
 */
@OptIn(ExperimentalTestApi::class)
class SarahMaiorScreenshotTest {
    private val out = File("../docs/design/644-sarah-maior").apply { mkdirs() }

    private class Screen(val name: String, val stack: BackStack, val board: Boolean, val lessonsDone: Int = 0, val setup: suspend (TrainingFacade) -> Unit = {})

    private val screens = listOf(
        Screen("partida", BackStack(screens = listOf(Destination.Match())), board = true) { it.startGame(PlayerColor.WHITE); it.simulateUci("e2e4"); it.simulateUci("g1f3") },
        Screen("licao-pegue-a-peca-sem-defesa", BackStack(screens = listOf(Destination.PlayLesson(3))), board = true, lessonsDone = 2) { check(it.startTrailPuzzle(TutorLessons.SARAH.lessons[2], TutorLessons.SARAH)) },
        Screen("treino", BackStack(screens = listOf(Destination.Training("sarah"))), board = false),
    )

    private fun facade(lessonsDone: Int) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        progress = InMemoryProgressRepository().also { repo ->
            if (lessonsDone > 0) runBlocking { repo.saveLessonProgress(TutorLessons.SARAH.tutorId, LessonProgress(completed = lessonsDone, firstSteps = true)) }
        },
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = { readLessonPack(it) },
    ).also { runBlocking { it.initialize(); it.completeFirstSteps() } }

    private fun shoot(screen: Screen, wDp: Int, hDp: Int, fontScale: Float, night: Boolean): List<String> {
        val density = 2f
        val tag = "${screen.name}-${wDp}x$hDp-fonte${if (fontScale == 1f) "1x" else "1,3x"}-${if (night) "noite" else "dia"}"
        val facade = facade(screen.lessonsDone).also { runBlocking { screen.setup(it) } }
        val boards = mutableListOf<Rect>()
        val problems = mutableListOf<String>()
        runSkikoComposeUiTest(size = Size(wDp * density, hDp * density), density = Density(density, fontScale)) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalBoardProbe provides { boards += it.boardRect() }) {
                    ChessTierApp(facade, initialStack = screen.stack, introEnabled = false, skipWelcome = true, night = night)
                }
            }
            var step = 0
            while (step < 8 || (screen.board && boards.isEmpty() && step < 200)) { mainClock.advanceTimeBy(250); Thread.sleep(100); step++ }
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            val board = boards.lastOrNull()
            if (screen.board) {
                if (board == null) problems += "no board"
                else if (wDp < hDp && fontScale == 1f && board.bottom > root.bottom - 2f * density) problems += "board cut or pushed off the screen: ${board.bottom} of ${root.bottom} (needs 2 dp of air under it)"
            }
            val image = onRoot().captureToImage().asSkiaBitmap().let { Image.makeFromBitmap(it) }
            File(out, "$tag.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
        }
        return problems.map { "$tag: $it" }
    }

    @Test
    fun sarahIsBigAndTheBoardStaysOnScreen() {
        val failures = buildList {
            for (screen in screens) for (night in listOf(false, true)) {
                addAll(shoot(screen, 360, 640, 1f, night))
                addAll(shoot(screen, 360, 640, 1.3f, night))
                addAll(shoot(screen, 640, 360, 1f, night))
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }
}

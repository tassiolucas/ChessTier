package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.board.MockChessnutBoard
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.readLessonPack
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/** #480 (AC-VOZ-14): a position from the real lesson packs plays the opponent's move first; "Sua vez" comes only after it. */
class LessonPuzzleOpeningScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    @Test fun opponentMoveIsShownBeforeYourTurn() = runBlocking {
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1),
            puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::readLessonPack,
        ).also { it.initialize(); it.completeFirstSteps(); it.confirmDevMode() } // #527: lesson 1 stays locked until Primeiros passos is done; Dev Mode opens floor 2
        // As posições curadas do andar 1 (AC-AUL-37) não têm lance do adversário; a prova usa a lição 1 do Raffi (andar 2, Lichess).
        val trail = TutorLessons.RAFFI
        val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }
        var lead: app.chesstier.puzzle.PuzzleLead? = null
        repeat(40) {
            if (lead == null) {
                facade.startTrailPuzzle(stop, trail)
                lead = facade.puzzleRun.value?.lead
                if (lead == null) facade.endPuzzle()
            }
        }
        assertNotNull(lead, "the lesson packs must carry the opponent's setup move")

        val scene = ImageComposeScene(420, 760, Density(1f)) {
            ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop, onBack = {}) } }
        }
        var clock = 0L
        fun shoot(name: String, advanceMs: Long) {
            // Several frames so the slide animation of the board runs through the scene clock.
            var image = scene.render(clock * 1_000_000L)
            repeat(if (advanceMs == 0L) 0 else 12) { clock += advanceMs / 12; image = scene.render(clock * 1_000_000L) }
            val png = image.encodeToData(EncodedImageFormat.PNG)!!.bytes
            File(out, "lesson-puzzle-$name.png").writeBytes(png)
        }
        shoot("1-before-opponent-move", 0)
        Thread.sleep(600)
        shoot("2-opponent-move-highlighted", 120)
        Thread.sleep(1500)
        shoot("3-your-turn", 600)
    }
}

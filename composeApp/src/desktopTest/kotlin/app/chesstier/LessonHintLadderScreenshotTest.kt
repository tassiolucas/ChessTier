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
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

class LessonHintLadderScreenshotTest {
    private val out = File("build/lesson-hints").apply { mkdirs() }

    private fun run(night: Boolean, seed: Int) = runBlocking {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(seed), puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::readLessonPack).also { it.initialize() }
        val trail = TutorLessons.SARAH
        val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }
        facade.startTrailPuzzle(stop, trail)
        val scene = ImageComposeScene(420, 760, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { LessonPuzzleScreen(facade, trail, stop, onBack = {}) } }
        }
        var clock = 0L
        fun settle(ms: Long) { val end = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < end) { clock += 16; scene.render(clock * 1_000_000L); Thread.sleep(16) } }
        fun shoot(name: String) {
            settle(700)
            val png = scene.render(clock * 1_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes
            File(out, "s$seed-${if (night) "night" else "day"}-$name.png").writeBytes(png)
        }
        settle(2500)
        shoot("0-sem-dica")
        for (i in 1..3) { facade.puzzleHintOnTable(); shoot("$i-dica$i") }
        println("hint-ladder seed=$seed id=${facade.puzzleRun.value?.puzzleId} lead=${facade.puzzleRun.value?.lead != null}")
    }

    @Test fun ladder() { for (seed in listOf(1, 2)) for (n in listOf(false, true)) run(n, seed) }
}

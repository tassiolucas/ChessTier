package app.chesstier.academy.notation

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Course list and exercises in day and night (#344). Prints go to build/screenshots. */
class NotationScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val progress = NotationProgressStore(InMemoryKeyValueStore()).also { it.markDone("sq-e4") }

    private fun shoot(name: String, night: Boolean, height: Int = 1100, content: @androidx.compose.runtime.Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (height * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    private fun pair(name: String, height: Int = 1100, content: @androidx.compose.runtime.Composable () -> Unit) {
        val day = shoot("$name-day", false, height, content)
        val night = shoot("$name-night", true, height, content)
        assertTrue(day.isNotEmpty()); assertFalse(day.contentEquals(night))
    }

    @Test fun listRenders() = pair("notation-list", 1300) { NotationCourseScreen(progress, onOpen = {}) }

    @Test fun tapSquareRenders() = pair("notation-tap") { NotationExerciseScreen(TapSquare("t", "e4"), onSolved = {}) }

    @Test fun playMoveRenders() = pair("notation-play") {
        NotationExerciseScreen(NotationCourse.exercises.first { it.id == "mv-knight" }, onSolved = {})
    }

    @Test fun chooseNotationRenders() = pair("notation-pick") {
        NotationExerciseScreen(NotationCourse.exercises.first { it.id == "pick-knight" }, onSolved = {})
    }

    @Test fun quizRenders() = pair("notation-quiz") {
        NotationExerciseScreen(NotationCourse.exercises.first { it.id == "gm-reply" }, onSolved = {})
    }

    @Test fun sequenceRenders() = pair("notation-sequence") {
        NotationExerciseScreen(NotationCourse.exercises.first { it.id == "gm-seq-open" }, onSolved = {})
    }

    /** Every quiz has its texts in the UI map (a missing id would crash when opened). */
    @Test fun everyExerciseOpens() {
        NotationCourse.exercises.forEach { e -> shoot("notation-all-${e.id}", false, 1100) { NotationExerciseScreen(e, onSolved = {}) } }
    }
}

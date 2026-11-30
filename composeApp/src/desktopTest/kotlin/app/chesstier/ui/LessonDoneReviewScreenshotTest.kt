package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.ui.lessons.LessonDoneReview
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #512 prints: a done lesson opens in review (never empty) with "Refazer a aula"; day/night. */
class LessonDoneReviewScreenshotTest {
    private val out = File("../docs/design/512-redo-lesson").apply { mkdirs() }

    @Test
    fun reviewStateInDayAndNight() {
        for (night in listOf(false, true)) {
            val scene = ImageComposeScene(720, 1280, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) {
                    PaperBackground {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Como andam torre, bispo e dama", style = ChessTier.type.action, color = ChessTier.colors.ink)
                            LessonDoneReview(onRedo = {}, onBack = {})
                        }
                    }
                }
            }
            for (frame in 0..5) scene.render(frame * 60_000_000L).close()
            val image = scene.render(6 * 60_000_000L)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            File(out, "review-${if (night) "night" else "day"}.png").writeBytes(bytes)
            assertTrue(bytes.size > 2_000)
            image.close()
            scene.close()
        }
    }
}

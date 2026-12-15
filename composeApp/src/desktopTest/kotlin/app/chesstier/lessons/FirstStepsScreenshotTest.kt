package app.chesstier.lessons

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.lessons.firststeps.CapturePuzzle
import app.chesstier.lessons.firststeps.CaptureOutcome
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.lessons.firststeps.StarRun
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** lição 1 "Primeiros passos" (#477): every screen in day/night, 360×640 at font 1.0 and 1.3. Prints go to build/screenshots/aula1. */
class FirstStepsScreenshotTest {
    private val out = File("build/screenshots/aula1").apply { mkdirs() }

    private fun flows(): Map<String, FirstStepsFlow> {
        val rook = StarRun.demo(app.chesstier.lessons.firststeps.FirstPiece.ROOK)
        val challenge = StarRun.challenge(app.chesstier.lessons.firststeps.FirstPiece.ROOK).moveTo("f6")!!
        return linkedMapOf(
            "1-abertura" to FirstStepsFlow(),
            "2a-tabuleiro" to FirstStepsFlow(stage = FirstStepsStage.BOARD),
            "2a2-posicao-inicial-peoes" to FirstStepsFlow(stage = FirstStepsStage.START_POSITION),
            "2b-posicao-inicial" to FirstStepsFlow(stage = FirstStepsStage.START_POSITION, placed = 2, groupPlaced = mapOf("b1" to 'N', "g8" to 'n')),
            "3-torre" to FirstStepsFlow(stage = FirstStepsStage.PIECE, run = rook),
            "4-desafio-torre" to FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, run = challenge),
            "5-valores" to FirstStepsFlow(stage = FirstStepsStage.VALUES, compared = listOf(
                app.chesstier.lessons.firststeps.FirstPiece.ROOK, app.chesstier.lessons.firststeps.FirstPiece.KNIGHT)),
            "6-captura-dica1" to FirstStepsFlow(stage = FirstStepsStage.CAPTURE, hints = 1),
            "6b-captura-dica2" to FirstStepsFlow(stage = FirstStepsStage.CAPTURE, hints = 2),
            "7a-fim" to FirstStepsFlow(stage = FirstStepsStage.FINISH),
            "7b-teste" to FirstStepsFlow().startTest(),
            "7c-teste-passou" to FirstStepsFlow(stage = FirstStepsStage.TEST, testIndex = 2, outcome = app.chesstier.lessons.firststeps.CaptureOutcome.RIGHT),
        )
    }

    private fun shoot(name: String, flow: FirstStepsFlow, night: Boolean, font: Float): ByteArray {
        val density = 2.5f
        val scene = ImageComposeScene((360 * density).toInt(), (640 * density).toInt(), Density(density, font)) {
            ChessTierTheme(night = night) {
                // The celebration screen is shot with "Reduzir movimento" on: its final frame at once, not mid-entrance.
                androidx.compose.runtime.CompositionLocalProvider(app.chesstier.ui.LocalReduceMotion provides name.startsWith("7c")) {
                    PaperBackground { FirstStepsContent(flow, {}, {}, {}) }
                }
            }
        }
        scene.render(0) // first frame lays out; the scroll state (fade) is only known from the second one
        val image = scene.render(16_000_000)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun everyScreenRendersInDayAndNightAtBothFontSizes() {
        for ((name, flow) in flows()) for (font in listOf(1f, 1.3f)) {
            val tag = if (font == 1f) "" else "-f13"
            val day = shoot("$name.dia$tag", flow, night = false, font = font)
            val night = shoot("$name.noite$tag", flow, night = true, font = font)
            assertTrue(day.isNotEmpty(), name)
            assertFalse(day.contentEquals(night), "$name: day and night must differ")
        }
    }

    /** The lesson list with the "Primeiros passos" card (open, then done) in day/night. */
    @Test
    fun theListShowsThePrimeirosPassosCardOutsideTheFifteen() {
        for ((name, progress, notice) in listOf(
            Triple("lista-nova", LessonProgress(), null),
            Triple("lista-pulou", LessonProgress(firstSteps = true), null),
        )) for (night in listOf(false, true)) {
            val density = 1.5f
            // 360 dp wide and tall enough for the whole list: the card sits at the foot, under lesson 1
            val scene = ImageComposeScene((360 * density).toInt(), (2700 * density).toInt(), Density(density, 1f)) {
                ChessTierTheme(night = night) {
                    PaperBackground {
                        app.chesstier.ui.lessons.LessonsContent(TutorLessons.SARAH, progress, {}, {}, onOpenFirstSteps = {}, notice = notice)
                    }
                }
            }
            scene.render(0)
            val image = scene.render(16_000_000)
            File(out, "$name.${if (night) "noite" else "dia"}.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
            image.close()
            scene.close()
        }
    }

    @Test
    fun hintsAndAnswersChangeTheCaptureScreen() {
        val none = shoot("cap-0", FirstStepsFlow(stage = FirstStepsStage.CAPTURE), false, 1f)
        val one = shoot("cap-1", FirstStepsFlow(stage = FirstStepsStage.CAPTURE, hints = 1), false, 1f)
        val right = shoot("cap-r", FirstStepsFlow(stage = FirstStepsStage.CAPTURE, outcome = CaptureOutcome.RIGHT), false, 1f)
        assertFalse(none.contentEquals(one))
        assertFalse(none.contentEquals(right))
        assertTrue(CapturePuzzle.LESSON.values.isNotEmpty())
    }
}

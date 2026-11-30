package app.chesstier.lessons

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.LessonMatchScreen
import app.chesstier.ui.lessons.LessonMatchUi
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Boards 2j (match) and 2j-b (Options open) in day and night. Prints go to build/screenshots. */
class LessonMatchScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val ui = LessonMatchUi(
        name = "Sarah", elo = 125, kicker = "LIÇÃO 5 · PARTIDA PELO MEIO",
        speech = "Parou no meu carrinho? Pegamos a partida no meio, você tá na frente, mas não relaxa.",
        turn = "SUA VEZ · BRANCAS", placement = "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R",
        theirClock = "10:00", yourClock = "10:00", footer = "LIÇÃO 5 DE 15",
    )

    private fun shoot(name: String, night: Boolean, options: Boolean): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground { LessonMatchScreen(ui, options, {}, {}, {}, {}, {}, {}) }
            }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun matchRendersInDayAndNight() {
        val day = shoot("lessons-5c-match-day", night = false, options = false)
        val night = shoot("lessons-5c-match-night", night = true, options = false)
        assertTrue(day.isNotEmpty())
        assertFalse(day.contentEquals(night), "day and night must differ")
    }

    @Test
    fun optionsMenuChangesTheScreenInDayAndNight() {
        for (night in listOf(false, true)) {
            val tag = if (night) "night" else "day"
            val closed = shoot("lessons-5c-match-$tag", night, options = false)
            val open = shoot("lessons-5c-match-options-$tag", night, options = true)
            assertFalse(closed.contentEquals(open), "options sheet must show in $tag")
        }
    }
}

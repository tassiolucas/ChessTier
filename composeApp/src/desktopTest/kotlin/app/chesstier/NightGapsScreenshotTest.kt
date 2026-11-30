package app.chesstier

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.board.MockChessnutBoard
import app.chesstier.lessons.Resident
import app.chesstier.lessons.ResidentRoster
import app.chesstier.ui.CardPanel
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.HomeSettingsContent
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.ResidentBadge
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #419: night screenshots of the screens the regression did not cover yet: Ajustes sheet and the resident badge. */
class NightGapsScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f

    private fun shoot(name: String, widthDp: Int, heightDp: Int, night: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
        val scene = ImageComposeScene((widthDp * density).toInt(), (heightDp * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { Box(Modifier.padding(24.dp)) { content() } } }
        }
        val bytes = try {
            var image = scene.render(0)
            for (frame in 1..10) { image.close(); image = scene.render(frame * 50_000_000L) }
            (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes.also { image.close() }
        } finally { scene.close() }
        File(out, "$name-${if (night) "night" else "day"}.png").writeBytes(bytes)
    }

    @Test
    fun settingsSheetInDayAndNight() {
        for (night in listOf(false, true)) {
            val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
            shoot("settings-sheet", 412, 1000, night) { CardPanel("Ajustes") { HomeSettingsContent(facade, {}, {}) } }
        }
        assertTrue(File(out, "settings-sheet-night.png").length() > 0)
    }

    @Test
    fun residentBadgeInDayAndNight() {
        val profile = ResidentRoster.all.first()
        val resident = Resident(profile, profile.stops.first())
        for (night in listOf(false, true)) {
            shoot("resident-badge", 412, 320, night) {
                Column {
                    ResidentBadge(resident, playerScore = null, finished = false)
                    ResidentBadge(resident, playerScore = 1.0, finished = true)
                }
            }
        }
        assertTrue(File(out, "resident-badge-night.png").length() > 0)
    }
}

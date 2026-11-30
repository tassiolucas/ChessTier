package app.chesstier.training

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.training.TrainingActions
import app.chesstier.ui.training.TrainingContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Training screenshots (board 2e: Raffi, lesson 3 in progress), day and night, and the resources the domain points to. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class TrainingScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val actions = TrainingActions({}, {}, {})
    private val raffi = Roster.byId("raffi")!!

    private fun state(floor: FloorProgress, done: Int = 3) =
        TrainingUiState.from(raffi, floor, LessonPositions(mapOf("raffi_3" to done)))!!

    private fun shoot(name: String, state: TrainingUiState, night: Boolean): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { TrainingContent(state, actions) } }
        }
        val bytes = try {
            var image = scene.render(0)
            for (frame in 1..30) {
                Thread.sleep(50)
                image.close()
                image = scene.render(frame * 50_000_000L)
            }
            (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes.also { image.close() }
        } finally {
            scene.close()
        }
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun raffiLessonThreeInDayAndNight() {
        val inProgress = state(FloorProgress.Training(2))
        val day = shoot("training-day", inProgress, night = false)
        val night = shoot("training-night", inProgress, night = true)
        assertTrue(day.isNotEmpty() && night.isNotEmpty())
        assertFalse(day.contentEquals(night))
    }

    @Test
    fun challengeFooterChangesWhenOpened() {
        val locked = shoot("training-locked-footer", state(FloorProgress.Training(3), done = 0), night = false)
        val open = shoot("training-open-footer", state(FloorProgress.ChallengeOpen(4), done = 0), night = false)
        assertFalse(locked.contentEquals(open))
    }

    @Test
    fun everyLessonAndCharacterTextHasAResource() {
        val keys = listOf("sarah", "raffi").flatMap { id ->
            LessonCatalog.forOpponent(id)!!.map { it.titleKey } + "opponent_${id}_training_line" + "opponent_${id}_subject"
        }
        keys.forEach { assertNotNull(Res.allStringResources[it], "missing string resource $it") }
    }
}

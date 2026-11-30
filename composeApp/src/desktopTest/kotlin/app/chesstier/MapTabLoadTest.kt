package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.map.LessonsMapScreen
import app.chesstier.ui.map.LessonsMapTab
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/** LessonsMapTab starts with an empty journey and must land on the real current stop once the journey loads. */
class MapTabLoadTest {
    private val density = 2.5f
    private val loaded = JourneyProgress(listOf(FloorProgress.Won, FloorProgress.Training(2)) + List(10) { FloorProgress.Locked })

    private fun settle(scene: ImageComposeScene): ByteArray {
        var image = scene.render(0)
        for (frame in 1..30) {
            Thread.sleep(30)
            image.close()
            image = scene.render(frame * 30_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        return bytes
    }

    private fun scene(content: @androidx.compose.runtime.Composable () -> Unit) =
        ImageComposeScene((412 * density).toInt(), (400 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme { PaperBackground { content() } }
        }

    private fun direct(journey: JourneyProgress): ByteArray {
        val s = scene { LessonsMapScreen(journey, {}) }
        return try { settle(s) } finally { s.close() }
    }

    @Test
    fun mapTabOpensOnTheCurrentStopAfterTheJourneyLoads() {
        val repo = InMemoryProgressRepository().also { runBlocking { it.saveJourney(loaded) } }
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        val s = scene { LessonsMapTab(facade, {}) }
        try {
            val before = settle(s)
            runBlocking { facade.initialize() }
            val after = settle(s)
            assertContentEquals(direct(loaded), after, "after the load LessonsMapTab must look exactly like the map built from the loaded journey")
            assertFalse(before.contentEquals(after), "the screen did not rebuild after the journey loaded")
        } finally {
            s.close()
        }
    }
}

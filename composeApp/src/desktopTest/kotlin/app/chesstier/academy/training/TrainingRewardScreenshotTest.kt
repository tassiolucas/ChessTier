package app.chesstier.academy.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.academy.mastery.MasteryBook
import app.chesstier.academy.mastery.MasteryStore
import app.chesstier.academy.mastery.TrainingResult
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingThemes
import app.chesstier.training.session.TrainingTrack
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.endgames.EndgamesScreen
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-ACA-26: prints of the stars and the medal of an Academy training without chapters, with a real pack (the Italian): the end
 * screen and the row of the list of endings, in portrait, landscape and font 1.3, day and night. Evidence in build/screenshots/maestria.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TrainingRewardScreenshotTest {
    private val out = File("build/screenshots/maestria").apply { mkdirs() }
    private val pack = checkNotNull(TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/italiana.json").readText()))
    private val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})
    private val ctx = TrainingContext(pack.title, "", true, null, eloBefore = 612, eloAfter = 624, reviewDays = 1)

    private class Shape(val name: String, val w: Int, val h: Int, val font: Float)
    private val shapes = listOf(Shape("retrato", 360, 800, 1f), Shape("paisagem", 800, 360, 1f), Shape("retrato-fonte13", 360, 800, 1.3f))

    private fun shoot(name: String, shape: Shape, night: Boolean, height: Int = shape.h, content: @androidx.compose.runtime.Composable () -> Unit) {
        val scene = ImageComposeScene(shape.w * 2, height * 2, Density(2f, shape.font)) { ChessTierTheme(night = night) { PaperBackground { content() } } }
        scene.render(0)
        scene.render(2_000_000_000L)
        val image = scene.render(6_000_000_000L) // past the celebration and the last star
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name-${shape.name}-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
    }

    private val noBoard = BoardInteraction({ false }, { emptySet() }, { _, _ -> })

    @Test fun endWithStarsAndMedal() {
        val done = TrainingView.Done(moves = 6, cards = 6, hardOnes = 0, errors = 0)
        val silver = MasteryStore(InMemoryKeyValueStore()).record("openings", pack.id, TrainingResult(errors = 0, helps = 0, bestCombo = 12), day = 10)
        val bronze = MasteryStore(InMemoryKeyValueStore()).record("openings", pack.id, TrainingResult(errors = 2, helps = 0, bestCombo = 2), day = 10)
        for (shape in shapes) for (night in listOf(false, true)) {
            shoot("fim-prata", shape, night) { TrainingScreen(done, ctx.copy(reward = silver), noBoard, actions) }
            shoot("fim-bronze", shape, night) { TrainingScreen(done.copy(errors = 2), ctx.copy(reward = bronze), noBoard, actions) }
        }
    }

    @Test fun listOfEndingsWithTheMedals() {
        val ids = listOf("krk", "square", "opposition").mapNotNull { TrainingThemes.packFor(TrainingTrack.ENDGAMES, it) }
        var book = MasteryBook()
        val results = listOf(TrainingResult(2, 0), TrainingResult(0, 0), TrainingResult(0, 1))
        ids.forEachIndexed { i, id -> book = book.record("endgames", id, results[i], day = 10).first }
        val env = AcademyMasteryEnv(MutableStateFlow(book)) { _, _, _ -> null }
        for (shape in shapes) for (night in listOf(false, true)) {
            shoot("finais-lista", shape, night, height = 1300) {
                CompositionLocalProvider(LocalAcademyMastery provides env) { EndgamesScreen(done = setOf("krk"), onOpen = {}, onPlay = {}) }
            }
        }
    }
}

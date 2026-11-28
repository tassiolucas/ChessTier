package app.chesstier

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.board.MockChessnutBoard
import app.chesstier.mistakes.MistakeEntry
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.MistakeOriginCard
import app.chesstier.ui.lessons.MistakeReviewEmpty
import app.chesstier.ui.lessons.MistakeReviewScreen
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/** #569: Treino livre screens (empty, done for today, and a position with its origin and theme), day and night, 360x640 at 1x and 1.3x font. */
class MistakeReviewScreenshotTest {
    private val out = File("build/screenshots/treino-livre").apply { mkdirs() }
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"

    private fun shoot(name: String, night: Boolean, fontScale: Float, content: @androidx.compose.runtime.Composable () -> Unit) {
        val density = 2f
        val scene = ImageComposeScene((360 * density).toInt(), (640 * density).toInt(), Density(density, fontScale)) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        repeat(10) { scene.render(it * 16_000_000L).close() }
        val image = scene.render(1_000_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name-${if (fontScale == 1f) "360x640" else "360x640-fonte-1_3x"}-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
    }

    private fun everyShape(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        for (night in listOf(false, true)) for (scale in listOf(1f, 1.3f)) shoot(name, night, scale, content)
    }

    @Test fun emptyStateExplainsAndOffersToPlay() =
        everyShape("vazio") { Column(Modifier.padding(16.dp)) { MistakeReviewEmpty(hasPending = false, onPlay = {}) } }

    @Test fun doneForTodayState() =
        everyShape("hoje-concluido") { Column(Modifier.padding(16.dp)) { MistakeReviewEmpty(hasPending = true, onPlay = {}) } }

    @Test fun originCardsOfEveryOrigin() {
        val entries = listOf(
            MistakeEntry("a", scholar, "h5f7", MistakeOrigin.GAME, "Sarah", "Erro grave na partida", 3, 1, listOf(5L), 6),
            MistakeEntry("b", scholar, "h5f7", MistakeOrigin.LESSON, "Sarah · O garfo", "Garfo", 1, 1, emptyList(), 1),
            MistakeEntry("c", scholar, "h5f7", MistakeOrigin.OPENING, "Defesa Siciliana", "Abertura", 1, 1, emptyList(), 1),
            MistakeEntry("d", scholar, "h5f7", MistakeOrigin.TACTICS, "Cravada", "Cravada", 1, 1, emptyList(), 1),
        )
        everyShape("origens") { Column(Modifier.padding(16.dp)) { entries.forEach { MistakeOriginCard(it, Modifier.padding(bottom = 8.dp)) } } }
    }

    @Test fun positionScreenShowsOriginAndTheme() = runBlocking {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also { it.initialize() }
        facade.reportMistake(MistakeOrigin.GAME, scholar, "h5f7", "Sarah", "Erro grave na partida")
        check(facade.startMistakeReview())
        everyShape("posicao") { MistakeReviewScreen(facade, onBack = {}, onPlay = {}) }
    }
}

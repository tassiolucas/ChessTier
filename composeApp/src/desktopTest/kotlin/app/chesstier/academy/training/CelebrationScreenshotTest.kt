package app.chesstier.academy.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.badge.BadgeEarnedUiState
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.badge.BadgeEarnedScreen
import app.chesstier.ui.training.LessonDone
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #487 final frame of the celebration (reduce motion = the settled picture), day and night, for training, lesson and exam day. */
class CelebrationScreenshotTest {
    private val out = File("build/screenshots/celebration").apply { mkdirs() }

    private fun shoot(name: String, content: @Composable () -> Unit) = listOf(false, true).forEach { night ->
        val scene = ImageComposeScene(390 * 2, 844 * 2, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground { content() } }
            }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
    }

    @Test fun training() = shoot("treino") {
        val ctx = TrainingContext("Italiana", "e4 e5 Nf3 Nc6 Bc4 Bc5", true, null, eloBefore = 612, eloAfter = 620, reviewDays = 1)
        val noop = {}
        TrainingScreen(TrainingView.Done(moves = 6, cards = 4, hardOnes = 0, errors = 0), ctx, BoardInteraction({ false }, { emptySet() }, { _, _ -> }),
            TrainingActions(noop, noop, noop, noop, noop, noop, noop, noop, noop))
    }

    @Test fun lesson() = shoot("aula") { LessonDone("Sarah", challengeOpen = true, onBack = {}) }

    @Test fun examDay() = shoot("prova") {
        BadgeEarnedScreen(BadgeEarnedUiState(1, "sarah", "Sarah", "badge_sarah", eloDelta = 8, newElo = 620, next = null), onContinue = {})
    }
}

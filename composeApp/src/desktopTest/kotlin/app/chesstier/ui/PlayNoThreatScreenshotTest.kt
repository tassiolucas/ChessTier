package app.chesstier.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/** #559 prints: match against the tutor without "O que ele ameaça?"; 360×640, day/night, font 1× and 1.3×. */
class PlayNoThreatScreenshotTest {
    private val out = File("../docs/design/559-sem-ameaca").apply { mkdirs() }

    @Test
    fun matchWithoutTheThreatButton() {
        val strings = File("src/commonMain/composeResources/values/strings.xml").readText()
        assertFalse("O que ele ameaça?" in strings && "match_threat_ask" in strings, "the threat button string must be gone")
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), sessions = SessionRepository(InMemoryKeyValueStore()))
        runBlocking { facade.initialize(); facade.startGame(PlayerColor.WHITE); facade.simulateUci("e2e4") }
        for (night in listOf(false, true)) for (scale in listOf(1f, 1.3f)) {
            val tag = "${if (night) "night" else "day"}-${if (scale == 1f) "1x" else "1.3x"}"
            val scene = ImageComposeScene(720, 1280, Density(2f, scale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) { PaperBackground { PlayScreen(facade, {}, false, {}, {}) } }
            }
            try {
                var image = scene.render(0)
                for (f in 1..30) { Thread.sleep(40); val n = scene.render(f * 40_000_000L); image.close(); image = n }
                File(out, "play-$tag.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
                image.close()
                if (scale > 1f) {
                    // Proof that the base text is only below the fold: the page scrolls and the bottom shows whole.
                    scene.sendPointerEvent(PointerEventType.Scroll, Offset(360f, 900f), scrollDelta = Offset(0f, 2000f))
                    var scrolled = scene.render(40 * 40_000_000L)
                    for (f in 1..20) { Thread.sleep(40); val n = scene.render((40 + f) * 40_000_000L); scrolled.close(); scrolled = n }
                    File(out, "play-$tag-rolada.png").writeBytes((scrolled.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
                    scrolled.close()
                }
            } finally { scene.close() }
        }
    }
}

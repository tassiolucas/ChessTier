package app.chesstier

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.board.MockChessnutBoard
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.CardPanel
import app.chesstier.ui.GameMenuContent
import app.chesstier.ui.HomeSettingsContent
import app.chesstier.ui.kit.LocalButtonTextAudit
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** #396: every button label in "Seu jogo" and "Ajustes do jogo" stays on one line, at 360 and 412 dp, day and night. */
class SheetButtonsOneLineTest {
    private enum class Sheet { SEU_JOGO_COACH, SEU_JOGO_PARTIDA, AJUSTES }

    private fun offenders(sheet: Sheet, widthDp: Int, night: Boolean): List<String> {
        val layouts = mutableListOf<TextLayoutResult>()
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        val density = 2.5f
        val scene = ImageComposeScene((widthDp * density).toInt(), (1400 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                CompositionLocalProvider(LocalButtonTextAudit provides { layouts += it }) {
                    // The dialog is inset 24 dp per side on a phone.
                    Box(Modifier.width((widthDp - 48).dp)) {
                        CardPanel("t") {
                            val scope = rememberCoroutineScope()
                            when (sheet) {
                                Sheet.AJUSTES -> HomeSettingsContent(facade, {}, {})
                                else -> GameMenuContent(facade, scope, true, {}, null, {}, {}, {}, {}, startOnCoachTab = sheet == Sheet.SEU_JOGO_COACH)
                            }
                        }
                    }
                }
            }
        }
        for (frame in 0..10) scene.render(frame * 50_000_000L).close()
        scene.close()
        return layouts.filter { it.lineCount > 1 || it.didOverflowWidth }
            .map { "${it.layoutInput.text.text} (${it.lineCount} lines, overflow=${it.didOverflowWidth})" }
    }

    @Test
    fun noButtonWrapsOrOverflows() {
        val failures = buildList {
            for (sheet in Sheet.entries) for (w in listOf(360, 412)) for (night in listOf(false, true)) {
                offenders(sheet, w, night).forEach { add("$sheet ${w}dp night=$night: $it") }
            }
        }
        assertTrue(failures.isEmpty(), "buttons wrapping:\n" + failures.joinToString("\n"))
    }
}

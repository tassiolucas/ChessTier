package app.chesstier.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.ui.DayColors
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.NightColors
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.DsButton
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #479: the orange accent is never a button colour; buttons only come in the design-system variants. */
class NoOrangeButtonTest {
    private fun hasColor(night: Boolean, target: Color): Boolean {
        val scene = ImageComposeScene(360, 400, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                Column(Modifier.padding(8.dp).width(300.dp)) {
                    DsButton("Próxima posição", {}, primary = true, modifier = Modifier.width(300.dp))
                    DsButton("Dica", {}, modifier = Modifier.width(300.dp))
                    ChessButton("Jogar", ButtonKind.Primary, {})
                    ChessButton("Voltar", ButtonKind.Secondary, {})
                }
            }
        }
        val img = scene.render(0L)
        val bmp = org.jetbrains.skia.Bitmap.makeFromImage(img)
        val t = target.toArgb()
        var found = false
        for (y in 0 until bmp.height) for (x in 0 until bmp.width) {
            val p = bmp.getColor(x, y)
            if (abs(((p shr 16) and 0xFF) - ((t shr 16) and 0xFF)) < 8 &&
                abs(((p shr 8) and 0xFF) - ((t shr 8) and 0xFF)) < 8 &&
                abs((p and 0xFF) - (t and 0xFF)) < 8
            ) found = true
        }
        scene.close()
        return found
    }

    @Test
    fun renderedButtonsNeverUseTheOrangeAccent() {
        assertTrue(hasColor(false, DayColors.ink), "detector sanity: the primary ink fill is found")
        assertTrue(!hasColor(false, DayColors.accent), "orange in a day button")
        assertTrue(!hasColor(true, NightColors.accent), "orange in a night button")
    }

    @Test
    fun buttonKindsAreTheDesignSystemOnes() {
        assertEquals(listOf("Primary", "Secondary", "Text", "Locked"), ButtonKind.entries.map { it.name })
    }

    @Test
    fun buttonSourcesNeverReadTheAccentColour() {
        val root = File("src/commonMain/kotlin/app/chesstier")
        val buttons = listOf("ui/kit/DsButton.kt", "ui/kit/ChessButton.kt", "academy/training/TrainingParts.kt")
        buttons.forEach { rel ->
            val src = File(root, rel).readText()
            assertTrue(!Regex("""\.accent\b""").containsMatchIn(src.substringBefore("internal fun ButtonRow")), "$rel reads the accent colour")
        }
    }

    @Test
    fun noParallelButtonComponentIsReintroduced() {
        val offenders = File("src/commonMain/kotlin").walkTopDown().filter { it.extension == "kt" }
            .filter { Regex("""\bfun PaperButton\b""").containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertTrue(offenders.isEmpty(), "legacy orange button back: $offenders")
    }
}

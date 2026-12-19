package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-REL-15: a tela "O app fechou na última vez" aparecia toda preta no iPad (modo escuro): o Text sem Surface/tema usa
 * conteúdo preto sobre a janela preta. Aqui a tela é renderizada sobre uma janela preta, como no iOS em modo escuro, e o
 * texto (título, relatório e botões) tem de aparecer.
 */
class PreviousCrashScreenTest {
    private val report = "CRASH [kotlin-nao-tratada] IllegalStateException: boom\n  at app.chesstier.game.GameLoop.engineReply"

    /** Fatia da tela (fração vertical [from, to]) como pixels; conta os claros (luminância > 0,5). */
    private fun brightPixels(bytes: ByteArray, from: Float, to: Float): Int {
        val bmp = Bitmap.makeFromImage(Image.makeFromEncoded(bytes))
        var n = 0
        for (y in (bmp.height * from).toInt() until (bmp.height * to).toInt()) for (x in 0 until bmp.width) {
            val c = bmp.getColor(x, y)
            val lum = (0.299 * ((c shr 16) and 255) + 0.587 * ((c shr 8) and 255) + 0.114 * (c and 255)) / 255
            if (lum > 0.5) n++
        }
        return n
    }

    private fun render(report: String, density: Float = 2f): ByteArray {
        val scene = ImageComposeScene(width = (360 * density).toInt(), height = (800 * density).toInt(), density = Density(density)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) { PreviousCrashScreen(report, onCopy = {}, onContinue = {}) }
        }
        scene.render(0).close()
        val image = scene.render(50_000_000L)
        val bytes = (image.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG) ?: error("PNG vazio")).bytes
        image.close(); scene.close()
        java.io.File("build/screenshots").mkdirs()
        java.io.File("build/screenshots/previous-crash-screen.png").writeBytes(bytes)
        return bytes
    }

    @Test fun AC_REL_15_titulo_aparece_sobre_janela_preta() {
        assertTrue(brightPixels(render(report), 0.0f, 0.1f) > 200, "título invisível (preto sobre preto)")
    }

    @Test fun AC_REL_15_relatorio_aparece_sobre_janela_preta() {
        assertTrue(brightPixels(render(report), 0.05f, 0.3f) > 200, "texto do relatório invisível")
    }

    @Test fun AC_REL_15_botoes_copiar_e_continuar_aparecem() {
        assertTrue(brightPixels(render(report), 0.85f, 1.0f) > 200, "botões invisíveis")
    }
}

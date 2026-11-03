package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.AppTab
import app.chesstier.ui.ChessTierApp
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * Renderiza o app real (Compose) para [facade] no tamanho de um celular (412×892 dp, densidade 2,5) e grava o PNG.
 * Usado pelas capturas de tela e pelo simulador de partidas.
 */
fun renderApp(facade: TrainingFacade, tab: AppTab, file: File, intro: Boolean = false) {
    val density = 2.5f
    val scene = ImageComposeScene(width = (412 * density).toInt(), height = (892 * density).toInt(), density = Density(density)) {
        ChessTierApp(facade, initialTab = tab, introEnabled = intro)
    }
    try {
        var image = scene.render(0)
        // Fontes e vetores carregam de forma assíncrona: renderiza alguns quadros.
        for (frame in 1..40) {
            Thread.sleep(50)
            image = scene.render(frame * 50_000_000L)
        }
        val data = image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")
        file.parentFile?.mkdirs()
        file.writeBytes(data.bytes)
    } finally {
        scene.close()
    }
}

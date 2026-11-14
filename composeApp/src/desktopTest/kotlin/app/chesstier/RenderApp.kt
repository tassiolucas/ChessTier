package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.sim.LARGURA_PAINEL_CHESSNUT
import app.chesstier.sim.PainelChessnut
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.ChessTierApp
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/**
 * Renderiza o app real (Compose) para [facade] no tamanho de um celular (412×892 dp, densidade 2,5) e grava o PNG.
 * Usado pelas capturas de tela e pelo simulador de partidas. Com [chessnut], o print ganha à direita o painel
 * do Chessnut simulado (peças físicas, LEDs e conexão).
 */
fun renderApp(facade: TrainingFacade, stack: BackStack, file: File, intro: Boolean = false, chessnut: SimulatedChessnutBoard? = null, selo: app.chesstier.badge.BadgeEvent? = null) {
    val density = 2.5f
    val largura = 412 + if (chessnut != null) LARGURA_PAINEL_CHESSNUT.value.toInt() else 0
    val scene = ImageComposeScene(width = (largura * density).toInt(), height = (892 * density).toInt(), density = Density(density)) {
        if (chessnut == null) {
            ChessTierApp(facade, initialStack = stack, introEnabled = intro, initialBadge = selo)
        } else {
            Row {
                Box(Modifier.width(412.dp)) { ChessTierApp(facade, initialStack = stack, introEnabled = intro, initialBadge = selo) }
                PainelChessnut(chessnut, Modifier.width(LARGURA_PAINEL_CHESSNUT))
            }
        }
    }
    try {
        var image = scene.render(0)
        // Fontes e vetores carregam de forma assíncrona: renderiza alguns quadros. Cada quadro é memória nativa
        // (Skia, fora do heap): fecha o anterior, senão o processo de teste cresce ~16 MB por quadro.
        for (frame in 1..40) {
            Thread.sleep(50)
            val next = scene.render(frame * 50_000_000L)
            image.close()
            image = next
        }
        try {
            val data = image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")
            file.parentFile?.mkdirs()
            file.writeBytes(data.bytes)
        } finally {
            image.close()
        }
    } finally {
        scene.close()
    }
}

/** Stack with the current match open as a full screen (the provisional entry from Início). */
val MatchStack: BackStack = BackStack().push(Destination.Match())

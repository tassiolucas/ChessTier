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
import kotlinx.coroutines.CoroutineDispatcher
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext

/**
 * Renderiza o app real (Compose) para [facade] no tamanho de um celular (412×892 dp, densidade 2,5) e grava o PNG.
 * Usado pelas capturas de tela e pelo simulador de partidas. Com [chessnut], o print ganha à direita o painel
 * do Chessnut simulado (peças físicas, LEDs e conexão).
 */
fun renderApp(facade: TrainingFacade, stack: BackStack, file: File, intro: Boolean = false, chessnut: SimulatedChessnutBoard? = null, selo: app.chesstier.badge.BadgeEvent? = null) {
    val density = 2.5f
    val largura = 412 + if (chessnut != null) LARGURA_PAINEL_CHESSNUT.value.toInt() else 0
    val despacho = DespachoNaThreadDoRender()
    val scene = ImageComposeScene(width = (largura * density).toInt(), height = (892 * density).toInt(), density = Density(density), coroutineContext = despacho) {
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
        // Com selo, menos quadros: o `delay` do selo corre em tempo real (1,8 s) e 40 quadros levam mais que isso,
        // então o print pegava o selo já apagado.
        for (frame in 1..(if (selo != null) QUADROS_COM_SELO else 40)) {
            Thread.sleep(50)
            despacho.drenar()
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

/**
 * Despachante da cena de print que NUNCA executa nada na thread de quem acorda a corrotina. Com o `Dispatchers.Unconfined` padrão do
 * `ImageComposeScene`, o `delay` do selo (tempo real) retomava a animação na thread `kotlinx.coroutines.DefaultExecutor`, em paralelo
 * com o `scene.render` da thread de teste: as duas travavam os monitores do relógio de quadros e do `FlushCoroutineDispatcher` em
 * ordem inversa (deadlock; AC-REL-09, regressivo 46317321408, CenariosOponenteTest.jogaOSeuAntesDeExecutarODele, 1500 s). Aqui os
 * despertares só entram numa fila e quem os executa é a própria thread que chama [drenar] / `render`.
 */
class DespachoNaThreadDoRender : CoroutineDispatcher() {
    private val fila = ConcurrentLinkedQueue<Runnable>()
    override fun dispatch(context: CoroutineContext, block: Runnable) { fila.add(block) }
    fun drenar() { while (true) (fila.poll() ?: return).run() }
}

/** 16 quadros de 50 ms (~0,8 s reais): o selo de primeira vez fica 2,2 s e está opaco a partir de 0,14 s. */
private const val QUADROS_COM_SELO = 16

/** Stack with the current match open as a full screen (the provisional entry from Início). */
val MatchStack: BackStack = BackStack().push(Destination.Match())

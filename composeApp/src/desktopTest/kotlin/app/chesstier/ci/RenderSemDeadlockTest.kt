package app.chesstier.ci

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.DespachoNaThreadDoRender
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import kotlin.test.assertEquals

/**
 * AC-REL-09 (gate de regressão): o print de um cenário não pode travar em deadlock entre o `scene.render` da thread de teste e o
 * `delay` em tempo real que acorda o Compose na thread DefaultExecutor (BroadcastFrameClock x FlushCoroutineDispatcher, exit 137).
 * Estresse: muitos `delay` curtos mudando estado animado enquanto a thread de teste renderiza sem pausa. Sem a correção
 * (`coroutineContext = Dispatchers.Unconfined`, o padrão do ImageComposeScene) trava; com [DespachoNaThreadDoRender] termina. A prova vermelha
 * (trocar o despacho por Unconfined) está no PR; o controle não fica na suíte porque deixaria threads em deadlock na JVM de teste. O render roda numa thread separada com prazo,
 * para o teste falhar com mensagem em vez de ficar pendurado.
 */
class RenderSemDeadlockTest {
    private fun estresse(cena: (@androidx.compose.runtime.Composable () -> Unit) -> ImageComposeScene, animaNoDespertar: Boolean = false, minimoMs: Long = 0, antes: () -> Unit): Boolean {
        val t = Thread {
            val scene = cena {
                var alvo by mutableStateOf(0f)
                val v by animateFloatAsState(alvo)
                // várias corrotinas: acordam do delay (DefaultExecutor) e já pedem quadro (withFrameNanos) dentro do despachante
                repeat(8) { i ->
                    LaunchedEffect(i) { val a = Animatable(0f); while (true) { delay(1); if (animaNoDespertar) a.animateTo(if (a.value == 0f) 1f else 0f, tween(1)) else androidx.compose.runtime.withFrameNanos { }; alvo = if (alvo == 0f) 1f else 0f } }
                }
                Box { if (v < 2f) Unit }
            }
            val fim = System.nanoTime() + minimoMs * 1_000_000L
            try { var q = 0; while (q < 20000 || System.nanoTime() < fim) { antes(); scene.render(q * 1_000_000L).close(); q++ } } finally { scene.close() }
        }.apply { isDaemon = true; start() }
        t.join(TimeUnit.SECONDS.toMillis(20))
        return !t.isAlive
    }

    @Test fun comODespachoDoPrintOStressTermina() {
        val despacho = DespachoNaThreadDoRender()
        val terminou = estresse({ c -> ImageComposeScene(100, 100, Density(1f), coroutineContext = despacho, content = c) }) { despacho.drenar() }
        assertEquals(true, terminou, "deadlock: o render não terminou em 20 s")
    }

    /**
     * AC-REL-09, caminho do `PlayBoardAcceptsTapTest` (rc-20261202c, shard 2): o selo faz `delay` e, ao acordar na DefaultExecutor,
     * `Animatable.animateTo` (withFrameNanos). Mesmo estresse, mas com a animação no despertar e o despachante do teste de tela.
     */
    @Test fun comODespachoDoTesteDeTelaOAnimatableNoDespertarTermina() {
        // Aquecimento: com a JVM fria o estresse com Unconfined não trava (verificado); o teste não pode depender de outro rodar antes.
        val quente = DespachoNaThreadDoRender()
        estresse({ c -> ImageComposeScene(100, 100, Density(1f), coroutineContext = quente, content = c) }) { quente.drenar() }
        val despacho = DespachoNaThreadDoRender()
        val terminou = estresse({ c -> ImageComposeScene(100, 100, Density(1f), coroutineContext = despacho, content = c) }, animaNoDespertar = true, minimoMs = 4000) { despacho.drenar() }
        assertEquals(true, terminou, "deadlock: o render não terminou em 20 s")
    }
}

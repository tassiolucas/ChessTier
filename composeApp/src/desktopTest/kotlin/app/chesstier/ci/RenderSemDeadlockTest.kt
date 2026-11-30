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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-REL-09 (gate de regressão): o print de um cenário não pode travar em deadlock entre o `scene.render` da thread de teste e o
 * `delay` em tempo real que acorda o Compose na thread DefaultExecutor (BroadcastFrameClock x FlushCoroutineDispatcher, exit 137).
 * Estresse: muitos `delay` curtos mudando estado animado enquanto a thread de teste renderiza sem pausa. Sem a correção
 * (`Dispatchers.Unconfined`, o padrão) trava; com [DespachoNaThreadDoRender] termina. O render roda numa thread separada com prazo,
 * para o teste falhar com mensagem em vez de ficar pendurado.
 */
class RenderSemDeadlockTest {
    private fun estresse(cena: (@androidx.compose.runtime.Composable () -> Unit) -> ImageComposeScene, antes: () -> Unit): Boolean {
        val t = Thread {
            val scene = cena {
                var alvo by mutableStateOf(0f)
                val v by animateFloatAsState(alvo)
                // várias corrotinas: acordam do delay (DefaultExecutor) e já pedem quadro (withFrameNanos) dentro do despachante
                repeat(8) { i ->
                    LaunchedEffect(i) { while (true) { delay(1); androidx.compose.runtime.withFrameNanos { }; alvo = if (alvo == 0f) 1f else 0f } }
                }
                Box { if (v < 2f) Unit }
            }
            try { for (q in 0 until 20000) { antes(); scene.render(q * 1_000_000L).close() } } finally { scene.close() }
        }.apply { isDaemon = true; start() }
        t.join(TimeUnit.SECONDS.toMillis(20))
        return !t.isAlive
    }

    @Test fun semACorrecaoOStressTravaEmDeadlock() {
        val terminou = estresse({ c -> ImageComposeScene(100, 100, Density(1f), coroutineContext = Dispatchers.Unconfined, content = c) }) { }
        assertTrue(!terminou, "controle: com o despachante padrão (Unconfined) o estresse devia travar")
    }

    @Test fun comODespachoDoPrintOStressTermina() {
        val despacho = DespachoNaThreadDoRender()
        val terminou = estresse({ c -> ImageComposeScene(100, 100, Density(1f), coroutineContext = despacho, content = c) }) { despacho.drenar() }
        assertEquals(true, terminou, "deadlock: o render não terminou em 20 s")
    }
}

package app.chesstier.ci

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.DespachoNaThreadDoRender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * AC-REL-09 (gate de regressão): o print de um cenário não pode deixar o Compose trabalhar numa thread que não a do `render`.
 * Defeito (regressivo 46317321408): o `delay` em tempo real do selo retomava a animação na thread DefaultExecutor, que travou
 * em deadlock com o `render` da thread de teste. Aqui o despertar de um `delay` registra em que thread retomou.
 */
private fun nome() = Thread.currentThread().name.substringBefore(" @")

class RenderSemThreadAlheiaTest {
    private fun threadQueRetomaAposDelay(cena: (@androidx.compose.runtime.Composable () -> Unit) -> ImageComposeScene, desenhar: (ImageComposeScene) -> Unit): String {
        var thread = ""
        val scene = cena { LaunchedEffect(Unit) { delay(30); thread = nome() } }
        try {
            for (q in 0..20) { Thread.sleep(20); desenhar(scene) }
        } finally { scene.close() }
        return thread
    }

    @Test fun semACorrecaoOdelayRetomaNaThreadAlheia() {
        val thread = threadQueRetomaAposDelay({ c -> ImageComposeScene(100, 100, Density(1f), coroutineContext = Dispatchers.Unconfined, content = c) }) { it.render(System.nanoTime()) }
        assertNotEquals(nome(), thread, "controle: o padrão (Unconfined) retoma fora da thread do render")
    }

    @Test fun comODespachoDoPrintOdelayRetomaNaThreadDoRender() {
        val despacho = DespachoNaThreadDoRender()
        val thread = threadQueRetomaAposDelay({ c -> ImageComposeScene(100, 100, Density(1f), coroutineContext = despacho, content = c) }) { despacho.drenar(); it.render(System.nanoTime()) }
        assertEquals(nome(), thread, "o delay retomou fora da thread do render (risco de deadlock)")
    }
}

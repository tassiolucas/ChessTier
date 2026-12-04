package app.chesstier.ui.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTierTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-LAY-01 (nada é cortado), balão longo da partida em retrato: a fala vem inteira, o balão tem altura máxima de [LINES] linhas
 * (a altura REAL das linhas renderizadas, não `lineHeight × 4`) e rola por dentro, acompanhando a fala. Nada de páginas por toque:
 * a voz da Sarah é sincronizada com o balão.
 */
@OptIn(ExperimentalTestApi::class)
class SpeechBubbleScrollTest {
    private val long = "Essa dama saiu cedo demais e o peão de f7 estava protegido pelo rei. Antes de capturar, pergunte: quem defende a casa? " +
        "Quer voltar o lance e procurar outro plano, ou seguir jogando para ver a resposta? Depois de Qxf7+ o rei responde Kxf7."

    private fun layoutOf(n: SemanticsNode): TextLayoutResult {
        val out = mutableListOf<TextLayoutResult>()
        n.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
        return out.first()
    }

    private fun scrollValue(i: SemanticsNodeInteraction) = i.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
    private fun scrollMax(i: SemanticsNodeInteraction) = i.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue()

    private fun ui(font: Float, block: androidx.compose.ui.test.SkikoComposeUiTest.() -> Unit) =
        runSkikoComposeUiTest(density = Density(2f, font)) { block() }

    private fun androidx.compose.ui.test.SkikoComposeUiTest.show(content: @androidx.compose.runtime.Composable () -> Unit) = setContent {
        ChessTierTheme(night = false) { CompositionLocalProvider(LocalBubbleLines provides LINES) { Box(Modifier.width(360.dp)) { content() } } }
    }

    @Test
    fun `AC-LAY-01 balao curto numa tela que rola nao mede o rolante com altura infinita`() {
        // Regressivo 1ec801bf: fala curta (<= LINES linhas) em pai sem limite de altura (Column com rolagem) derrubava a medida.
        for (font in listOf(1f, 1.3f)) ui(font) {
            show { Column(Modifier.verticalScroll(rememberScrollState())) { SpeechBubble("Boa jogada.", hasMore = false) } }
            onNodeWithText("Boa jogada.", useUnmergedTree = true).assertExists()
        }
    }

    @Test
    fun `AC-LAY-01 balao longo tem a altura de 4 linhas reais, o texto inteiro dentro e nada recortado`() {
        for (font in listOf(1f, 1.3f)) ui(font) {
            show { SpeechBubble(long, hasMore = false) }
            val window = onNodeWithTag("bubble-text", useUnmergedTree = true)
            val text = onNodeWithText("Essa dama", substring = true, useUnmergedTree = true).fetchSemanticsNode()
            val layout = layoutOf(text)
            assertTrue(layout.lineCount > LINES, "fonte $font: a fala de teste tem de passar de $LINES linhas (tem ${layout.lineCount})")
            // The text is whole: the box of the Text is as tall as its lines (the gate flags "altura 98 de 82px" otherwise).
            assertTrue(layout.getLineBottom(layout.lineCount - 1) <= text.size.height + 1f, "fonte $font: o texto é recortado pela própria caixa (${text.size.height}px de ${layout.getLineBottom(layout.lineCount - 1)}px)")
            // The window shows exactly 4 rendered lines.
            assertEquals(layout.getLineBottom(LINES - 1), window.fetchSemanticsNode().size.height.toFloat(), 1f, "fonte $font: janela do balão")
            // It scrolls inside, starting at the top (a static bubble starts at its first line).
            assertEquals(0f, scrollValue(window), "fonte $font: começa no topo")
            assertTrue(scrollMax(window) > 0f, "fonte $font: tem de rolar por dentro")
        }
    }

    @Test
    fun `AC-LAY-01 balao longo rola ate a ultima linha`() = ui(1.3f) {
        show { SpeechBubble(long, hasMore = false) }
        val window = onNodeWithTag("bubble-text", useUnmergedTree = true)
        window.performTouchInput { swipeUp() }
        waitForIdle()
        assertEquals(scrollMax(window), scrollValue(window), "chegou ao fim do texto")
    }

    @Test
    fun `AC-LAY-01 pai com pouca altura, a janela fecha em linha inteira, sem linha cortada ao meio`() = ui(1.3f) {
        setContent {
            ChessTierTheme(night = false) {
                CompositionLocalProvider(LocalBubbleLines provides LINES) {
                    Box(Modifier.width(360.dp).heightIn(max = 120.dp)) { SpeechBubble(long, hasMore = false) }
                }
            }
        }
        val window = onNodeWithTag("bubble-text", useUnmergedTree = true)
        val layout = layoutOf(onNodeWithText("Essa dama", substring = true, useUnmergedTree = true).fetchSemanticsNode())
        val h = window.fetchSemanticsNode().size.height.toFloat()
        assertTrue(h < layout.getLineBottom(LINES - 1) - 1f, "o pai tem de limitar a janela neste teste ($h)")
        assertTrue((0 until layout.lineCount).any { kotlin.math.abs(layout.getLineBottom(it) - h) <= 1f }, "janela de ${h}px termina no meio de uma linha")
    }

    @Test
    fun `AC-LAY-01 balao curto nao ganha rolagem nem janela maior que o texto`() = ui(1f) {
        show { SpeechBubble("Boa jogada!", hasMore = false) }
        val window = onNodeWithTag("bubble-text", useUnmergedTree = true)
        val layout = layoutOf(onNodeWithText("Boa jogada!", useUnmergedTree = true).fetchSemanticsNode())
        assertEquals(0f, scrollMax(window))
        assertEquals(layout.getLineBottom(0), window.fetchSemanticsNode().size.height.toFloat(), 1f)
    }

    /** #805: a fala longa em retrato com fonte 1,3 não rola enquanto é digitada; o começo da frase fica à vista. */
    @Test
    fun `AC-LAY-01 enquanto a fala e digitada o balao nao rola e o comeco fica a vista (805)`() {
        for (font in listOf(1f, 1.3f)) ui(font) {
            mainClock.autoAdvance = false
            show { TypingSpeechBubble(listOf(long)) }
            val window = onNodeWithTag("bubble-text", useUnmergedTree = true)
            repeat(400) {
                mainClock.advanceTimeBy(100)
                assertEquals(0f, scrollValue(window), "fonte $font: a digitação não pode rolar o balão (perde o começo da frase)")
            }
            assertTrue(scrollMax(window) > 0f, "fonte $font: depois de digitada, a fala longa ainda rola à mão")
        }
    }

    /** #805: a altura do balão é a final desde o primeiro caractere (medida da fala inteira), não cresce com a digitação. */
    @Test
    fun `AC-LAY-01 balao reserva a altura final da fala antes de digitar (805)`() {
        val medium = "Antes de capturar, pergunte: quem defende a casa? Se ninguém defende, pode pegar; se alguém defende, veja a troca."
        for (font in listOf(1f, 1.3f)) ui(font) {
            mainClock.autoAdvance = false
            show { TypingSpeechBubble(listOf(medium)) }
            val window = onNodeWithTag("bubble-text", useUnmergedTree = true)
            mainClock.advanceTimeBy(100)
            val first = window.fetchSemanticsNode().size.height
            repeat(400) { mainClock.advanceTimeBy(100) }
            val last = window.fetchSemanticsNode().size.height
            assertEquals(last, first, "fonte $font: a altura do balão mudou durante a digitação ($first -> $last)")
        }
    }

    @Test
    fun `AC-LAY-01 fala mostrada de uma vez comeca na primeira linha`() = ui(1.3f) {
        mainClock.autoAdvance = false
        show { TypingSpeechBubble(listOf(long), showAllAtOnce = true) }
        val window = onNodeWithTag("bubble-text", useUnmergedTree = true)
        repeat(10) { mainClock.advanceTimeBy(100) }
        assertEquals(0f, scrollValue(window), "texto inteiro à vista: o começo, não o fim")
    }

    private companion object { const val LINES = 4 }
}

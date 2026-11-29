package app.chesstier

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runSkikoComposeUiTest
import app.chesstier.board.MockChessnutBoard
import app.chesstier.navigation.LaunchTarget
import app.chesstier.qa.DebugFreeSpeech
import app.chesstier.qa.debugFreeMatch
import app.chesstier.ui.ChessTierApp
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * AC-JOG-07: o atalho `chesstier-debug://open/free-match` entra na partida (na aba Jogo livre) e não para na tela de
 * preparar a partida ("Começar a partida"). Monta o app como a MainActivity faz: pilha e ação vindas do alvo.
 */
@OptIn(ExperimentalTestApi::class)
class FreeMatchLaunchScreenshotTest {
    /** Which of [texts] are on screen after launching `free-match` with [params]. */
    private fun launch(params: Map<String, String>, vararg texts: String): Set<String> {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), writer = app.chesstier.ui.createDefaultCoachWriter(Random(1)))
        runBlocking { facade.initialize() }
        val target = "free-match"
        val stack = assertNotNull(LaunchTarget.resolve(target))
        val speech = DebugFreeSpeech.parse(params).getOrThrow()
        val action = assertNotNull(LaunchTarget.action(target, debugFreeMatch(params), speech = speech))
        val seen = mutableSetOf<String>()
        runSkikoComposeUiTest {
            mainClock.autoAdvance = false // a partida tem animação sem fim: waitForIdle nunca volta
            setContent { ChessTierApp(facade, initialStack = stack, introEnabled = false, skipWelcome = true, launchAction = action) }
            repeat(100) { Thread.sleep(50); mainClock.advanceTimeBy(50) } // a fachada corre em Dispatchers.Default: tempo real + quadros
            texts.filterTo(seen) { onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isNotEmpty() }
        }
        return seen
    }

    @Test fun `AC-JOG-07 free-match abre a partida e nao a tela de preparar`() {
        val seen = launch(mapOf("floor" to "1", "oelo" to "800"), "Começar a partida", "Sem lances ainda")
        assertEquals(setOf("Sem lances ainda"), seen, "esperava a partida; caiu na tela de preparar ou não abriu")
    }

    @Test fun `AC-LAY-01 free-match fala=longa mostra a fala longa real do catálogo`() {
        val seen = launch(mapOf("floor" to "1", "oelo" to "800", "fala" to "longa"), "Dama cedo vira alvo", "Seguir jogando")
        assertEquals(setOf("Dama cedo vira alvo"), seen)
    }

    @Test fun `AC-LAY-01 free-match fala=ensino abre o momento de ensino com Seguir jogando`() {
        val seen = launch(mapOf("floor" to "1", "oelo" to "800", "fala" to "ensino"), "Seguir jogando", "Voltar meu lance")
        assertEquals(setOf("Seguir jogando", "Voltar meu lance"), seen)
    }
}

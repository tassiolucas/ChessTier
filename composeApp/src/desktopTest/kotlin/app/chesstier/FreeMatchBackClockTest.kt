package app.chesstier

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runSkikoComposeUiTest
import app.chesstier.board.MockChessnutBoard
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.PlayerColor
import app.chesstier.game.TimeControl
import app.chesstier.journey.CommonBoardSet
import app.chesstier.navigation.LaunchAction
import app.chesstier.resources.Res
import app.chesstier.resources.match_back
import app.chesstier.resources.nav_free_play
import app.chesstier.ui.ChessTierApp
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-JOG-07 (docs/aceite/jogo-livre.md): "O botão Voltar pausa o relógio" na partida livre.
 * Dirige o app inteiro pelo caminho do atalho de lançamento, com o relógio da partida virtual (nenhum sleep):
 * o tempo só anda quando o teste o move. Ao sair da aba pelo Voltar o relógio do jogador para; ao reabrir a aba
 * Jogo livre ele retoma direto (sem tela "Retomar a partida") e volta a andar.
 */
@OptIn(ExperimentalTestApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
class FreeMatchBackClockTest {
    private class VirtualTime(@Volatile var now: Long = 1_000_000L) { fun advance(ms: Long) { now += ms } }

    @Test fun `AC-JOG-07 Voltar na partida livre pausa o relogio do jogador e a aba retoma`() = runSkikoComposeUiTest {
        mainClock.autoAdvance = false
        val time = VirtualTime()
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), gameTime = { time.now })
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        val setup = FreeMatchSetup(EngineKind.STOCKFISH, 1200, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, TimeControl(60_000))
        setContent { ChessTierApp(facade, introEnabled = false, skipWelcome = true, launchAction = LaunchAction.StartFreeMatch(setup), reduceMotion = true, night = false) }

        fun settle() = repeat(8) { mainClock.advanceTimeBy(250); Thread.sleep(40) }
        fun player() = facade.remainingMs(PlayerColor.WHITE)
        val back = Res.string.match_back
        val backLabel = runBlocking { org.jetbrains.compose.resources.getString(back) }
        val freeTab = runBlocking { org.jetbrains.compose.resources.getString(Res.string.nav_free_play) }

        // A partida está na aba, com a barra inferior (a aba "Jogo livre" aparece na barra).
        repeat(20) { if (facade.gameActive.value) return@repeat; settle() }
        assertTrue(facade.gameActive.value, "a partida livre começou")
        settle()
        assertTrue(onAllNodesWithText(freeTab, ignoreCase = true).fetchSemanticsNodes().isNotEmpty(), "barra inferior visível")

        time.advance(14_000)
        assertEquals(46_000L, player(), "0:46 restantes depois de 14 s")

        // Voltar: sai da aba, o relógio pausa.
        onAllNodesWithContentDescription(backLabel).onFirst().performClick()
        settle()
        time.advance(13_000)
        assertEquals(46_000L, player(), "Voltar pausou: 13 s fora e o relógio do jogador segue em 0:46")

        // Reabrir a aba Jogo livre retoma direto e o relógio volta a andar.
        onAllNodesWithText(freeTab, ignoreCase = true).onFirst().performClick()
        settle()
        time.advance(5_000)
        assertEquals(41_000L, player(), "ao reabrir a aba o relógio retoma")
    }
}

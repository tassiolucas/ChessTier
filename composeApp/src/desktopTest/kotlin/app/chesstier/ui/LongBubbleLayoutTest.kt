package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.match.HistoryCursor
import app.chesstier.match.MatchUiState
import app.chesstier.navigation.Destination
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.match.MatchContent
import androidx.compose.ui.test.onAllNodesWithTag
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.sim.OponenteRoteirizado
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #734 (achados do QA do #714), AC-LAY-01 (nada é cortado), partida com balão longo e momento de ensino.
 * Decisão do Dono (Mesa de 01/12): o balão longo mostra 4 linhas TAMBÉM na fonte grande (1,3x); o tabuleiro pode descer e o fim dele
 * aparece rolando. A prova roda em duas telas: 360x800 dp (densidade 2) e a do aparelho do QA, 411x914 dp (densidade 2,625), ambas com a
 * barra de status em cima e a de navegação embaixo (insets simulados como no aparelho).
 * (1) retrato: a janela do balão mostra 4 linhas, em fonte 1,0 e 1,3;
 * (2) paisagem, momento de ensino: a barra de lances fica inteira e visível, acima dos botões;
 * (3) paisagem com fala longa: a barra de lances não fica sob a navegação inferior.
 * Teste comum (não `*ScreenshotTest`): roda no compose-unit do PR.
 */
@OptIn(ExperimentalTestApi::class)
class LongBubbleLayoutTest {
    private val moves = listOf("e4", "e5", "Qh5", "Nc6", "Qxf7")
    private val fen = "r1bqkbnr/pppp1Qpp/2n5/4p3/4P3/8/PPPP1PPP/RNB1KBNR b KQkq - 0 3"
    private val long = "Essa dama saiu cedo demais e o peão de f7 estava protegido pelo rei. Antes de capturar, pergunte: quem defende a casa? " +
        "Quer voltar o lance e procurar outro plano, ou seguir jogando para ver a resposta? Depois de Qxf7+ o rei responde Kxf7 e a dama fica perdida."

    /** Tela em dp e densidade. [STATUS_BAR] e [NAV_BAR] são os insets que o aparelho reserva (no desktop os WindowInsets são zero). */
    private data class Screen(val w: Int, val h: Int, val density: Float)
    private val phones = listOf(Screen(360, 800, 2f), Screen(411, 914, 2.625f))
    private companion object {
        val STATUS_BAR = 28.dp
        val NAV_BAR = 24.dp
    }

    private fun SkikoComposeUiTest.screen(choice: Boolean, nav: Boolean) = setContent {
        ChessTierTheme(night = false) {
            PaperBackground {
                Column(Modifier.padding(top = STATUS_BAR)) {
                    Box(Modifier.weight(1f)) { match(choice) }
                    if (nav) BottomBar(Destination.FreePlay, onSelect = {}, modifier = Modifier.testTag("nav"), insets = WindowInsets(bottom = NAV_BAR))
                }
            }
        }
    }

    @Composable
    private fun match(choice: Boolean) {
        MatchContent(
            MatchUiState.of(2, "Sarah", PlayerColor.WHITE, true, fen, 582_000, 541_000, moves),
            listOf(long), HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {},
            showAllAtOnce = true,
            inPlaceOfMoveBar = if (!choice) null else ({
                Row(Modifier.fillMaxWidth().testTag("teaching-choice"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (label in listOf("Seguir jogando", "Tentar de novo", "Voltar meu lance")) DsButton(label, {}, Modifier.weight(1f))
                }
            }),
        ) { ChessBoardView(ChessGame.fromFen(fen).placement, PlayerColor.WHITE, null, null, Modifier.board()) }
    }

    private fun SkikoComposeUiTest.bounds(tag: String, density: Float) =
        onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.let { Rect(it.left / density, it.top / density, it.right / density, it.bottom / density) }

    private fun SkikoComposeUiTest.settle() { repeat(6) { mainClock.advanceTimeBy(250) }; waitForIdle() }

    private fun run(screen: Screen, font: Float, choice: Boolean, nav: Boolean, block: SkikoComposeUiTest.(Float) -> Unit) {
        val d = screen.density
        runSkikoComposeUiTest(size = Size(screen.w * d, screen.h * d), density = Density(d, font)) {
            mainClock.autoAdvance = false
            screen(choice, nav)
            settle()
            block(d)
        }
    }

    /** The move bar as the player sees it WITHOUT scrolling: visible part (clipped by the scroll area) and full height. */
    private fun SkikoComposeUiTest.moveBarAtRest(d: Float): Pair<Rect, Float> {
        val node = onNodeWithTag("move-bar", useUnmergedTree = true).fetchSemanticsNode()
        return bounds("move-bar", d) to node.size.height / d
    }

    @Test
    fun `AC-LAY-01 retrato, a janela do balao longo mostra 4 linhas em fonte 1,0 e 1,3`() {
        for (phone in phones) for (font in listOf(1f, 1.3f)) run(phone, font, choice = false, nav = true) {
            val window = onNodeWithTag("bubble-text", useUnmergedTree = true).fetchSemanticsNode()
            val out = mutableListOf<TextLayoutResult>()
            onNodeWithTag("sarah-area", useUnmergedTree = true) // the area exists
            val text = onNodeWithText("Essa dama", substring = true, useUnmergedTree = true).fetchSemanticsNode()
            text.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
            val layout = out.first()
            assertTrue(layout.lineCount > 4, "$phone fonte $font: a fala de teste tem de passar de 4 linhas")
            assertEquals(layout.getLineBottom(3), window.size.height.toFloat(), 1f, "$phone fonte $font: a janela do balão não mostra 4 linhas")
        }
    }

    /**
     * AC-LAY-01, reprova #750: a JANELA DE TEXTO do balão (não a reserva da área) tem 4 linhas reais mesmo quando a linha de baixo (chip/relógio) é mais alta
     * do que a conta da reserva previu (no aparelho a linha desenhada e o relógio diferem do nominal). Antes da correção o balão disputava a altura que
     * sobrava e caía para 3 linhas (a janela ficava com ~2,8 linhas visíveis).
     */
    @Test
    fun `AC-LAY-01 retrato, a janela do balao mantem 4 linhas mesmo com a linha de baixo mais alta que o previsto`() {
        for (phone in phones) for (font in listOf(1f, 1.3f)) {
            val d = phone.density
            runSkikoComposeUiTest(size = Size(phone.w * d, phone.h * d), density = Density(d, font)) {
                mainClock.autoAdvance = false
                setContent {
                    ChessTierTheme(night = false) {
                        PaperBackground {
                            Column(Modifier.padding(top = STATUS_BAR)) {
                                app.chesstier.ui.match.CoachRow("Sarah", app.chesstier.match.MatchPose.Idle, underBubble = { Box(Modifier.height(64.dp).width(10.dp)) }) {
                                    app.chesstier.ui.kit.SpeechBubble(long, hasMore = false)
                                }
                            }
                        }
                    }
                }
                settle()
                val window = onNodeWithTag("bubble-text", useUnmergedTree = true).fetchSemanticsNode()
                val out = mutableListOf<TextLayoutResult>()
                onNodeWithText("Essa dama", substring = true, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(out)
                assertEquals(out.first().getLineBottom(3), window.size.height.toFloat(), 1f, "$phone fonte $font: janela do balão com menos de 4 linhas (${window.size.height} px)")
            }
        }
    }

    @Test
    fun `AC-LAY-01 paisagem, no momento de ensino a barra de lances fica inteira e acima dos botoes`() {
        for (font in listOf(1f, 1.3f)) run(Screen(640, 360, 2f), font, choice = true, nav = false) { d ->
            val (bar, full) = moveBarAtRest(d)
            val choiceBar = bounds("teaching-choice", d)
            assertTrue(bar.height >= full - 0.5f, "fonte $font: barra de lances cortada (${bar.height} de $full dp)")
            assertTrue(bar.bottom <= choiceBar.top + 0.5f, "fonte $font: barra de lances ${bar} sob os botões ${choiceBar}")
        }
    }

    @Test
    fun `AC-LAY-01 paisagem 1,3 com fala longa, a barra de lances nao fica sob a navegacao inferior`() {
        for (phone in listOf(Screen(640, 360, 2f), Screen(914, 411, 2.625f))) run(phone, 1.3f, choice = false, nav = true) { d ->
            val (bar, full) = moveBarAtRest(d)
            val nav = bounds("nav", d)
            assertTrue(bar.bottom <= nav.top + 0.5f, "barra de lances $bar sob a navegação $nav")
            assertTrue(bar.height >= full - 0.5f, "barra de lances cortada (${bar.height} de $full dp)")
            // Achado baixo do QA: o 'Você' e o relógio do jogador ficavam sob a navegação até rolar; a área da Sarah não reserva as 4 linhas em paisagem (o painel rola).
            val you = onNodeWithText("Você", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.let { it.bottom / d }
            assertTrue(you <= nav.top + 0.5f, "'Você' (fundo em $you dp) sob a navegação $nav")
        }
    }

    /** Real scenario (#647): the queen handed over opens the teaching moment, with the navigation bar under the screen, in landscape. */
    @Test
    fun `AC-LAY-01 paisagem, partida real no momento de ensino, barra de lances inteira acima dos botoes e da navegacao`() {
        val d = 2f
        for (font in listOf(1f, 1.3f)) {
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(), engine = OponenteRoteirizado(listOf("e7e6", "a7a6", "b7b6")),
                sessions = SessionRepository(InMemoryKeyValueStore()), writer = createDefaultCoachWriter(Random(1001)),
            )
            runBlocking { facade.initialize(); facade.setTeachMode(TeachMode.ALWAYS); facade.startGame(PlayerColor.WHITE) }
            runSkikoComposeUiTest(size = Size(640 * d, 360 * d), density = Density(d, font)) {
                mainClock.autoAdvance = false
                setContent {
                    ChessTierTheme(night = false) {
                        PaperBackground {
                            Column {
                                Box(Modifier.weight(1f)) { PlayScreen(facade, {}, false, {}, {}) }
                                BottomBar(Destination.FreePlay, onSelect = {}, modifier = Modifier.testTag("nav"))
                            }
                        }
                    }
                }
                repeat(6) { mainClock.advanceTimeBy(250) }
                runBlocking {
                    facade.simulateUci("e2e3"); waitMoves(facade, 2)
                    facade.simulateUci("d1h5"); waitMoves(facade, 4)
                }
                val play = Thread { runBlocking { facade.simulateUci("h5h7") } }.also { it.start() }
                val end = System.currentTimeMillis() + 20_000
                while (onAllNodesWithTag("teaching-choice").fetchSemanticsNodes().isEmpty()) {
                    check(System.currentTimeMillis() < end) { "timeout: teaching moment" }
                    Thread.sleep(20); mainClock.advanceTimeBy(50)
                }
                settle()
                val (bar, full) = moveBarAtRest(d)
                val choiceBar = bounds("teaching-choice", d)
                val nav = bounds("nav", d)
                assertTrue(bar.height >= full - 0.5f, "fonte $font: barra de lances cortada (${bar.height} de $full dp)")
                assertTrue(bar.bottom <= choiceBar.top + 0.5f, "fonte $font: barra de lances $bar sob os botões $choiceBar")
                assertTrue(choiceBar.bottom <= nav.top + 0.5f, "fonte $font: botões $choiceBar sob a navegação $nav")
                runBlocking { facade.resolveTeaching(app.chesstier.coach.director.TeachingChoice.CONTINUE) }
                play.join(15_000)
            }
        }
    }

    private suspend fun waitMoves(facade: TrainingFacade, n: Int) {
        val end = System.currentTimeMillis() + 15_000
        while (facade.moves.value.size < n && System.currentTimeMillis() < end) kotlinx.coroutines.delay(20)
        check(facade.moves.value.size >= n) { "moves ${facade.moves.value}" }
    }
}

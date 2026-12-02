package app.chesstier.free

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchSetup
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FreeSetupRoute
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.desktopBackHandler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AC-JOG-13 (#790 fase 2): "Começar a partida" abre a bottom sheet de adversário e dificuldade; a partida só começa ao confirmar. */
@OptIn(ExperimentalTestApi::class)
class FreeOpponentSheetTest {
    private fun androidx.compose.ui.test.ComposeUiTest.open(presented: List<String>, started: MutableList<FreeMatchSetup>) {
        setContent {
            ChessTierTheme {
                PaperBackground { FreeSetupRoute(BoardPreference(app.chesstier.data.InMemoryKeyValueStore()), null, {}, { started += it }, playerElo = 1500, presentedTutors = presented) }
            }
        }
        onNodeWithText("Começar a partida").performClick()
    }

    @Test fun startOnlyOpensTheSheetAndOffersTheEngineAndOnlyPresentedTutors() = runComposeUiTest {
        val started = mutableListOf<FreeMatchSetup>()
        open(listOf("sarah"), started)
        assertEquals(0, started.size)
        onNodeWithText("Motor de xadrez").assertExists()
        onNodeWithText("Sarah").assertExists()
        onNodeWithText("Raffi").assertDoesNotExist()
        onNodeWithText("Fácil").assertExists()
        onNodeWithText("Médio").assertExists()
        onNodeWithText("Difícil").assertExists()
        onNodeWithText("Um pouco mais fácil").assertDoesNotExist()
        onNodeWithText("No meu nível").assertDoesNotExist()
    }

    @Test fun engineIsTheDefaultAndMediumKeepsThePlayersElo() = runComposeUiTest {
        val started = mutableListOf<FreeMatchSetup>()
        open(listOf("sarah"), started)
        onNodeWithText("Jogar").performClick()
        val setup = started.single()
        assertNull(setup.tutorId)
        assertEquals(1500, setup.elo)
    }

    @Test fun tutorPlaysAtItsFixedEloPlusTheDifficulty() = runComposeUiTest {
        val started = mutableListOf<FreeMatchSetup>()
        open(listOf("sarah"), started)
        onNodeWithText("Sarah").performClick()
        onNodeWithText("Difícil").performClick()
        onNodeWithText("Jogar").performClick()
        val setup = started.single()
        assertEquals("sarah", setup.tutorId)
        assertEquals(EngineKind.STOCKFISH, setup.engine)
        assertEquals(300, setup.elo) // Sarah: faixa 0-400 = 200 fixo, Difícil +100
    }

    /** AC-JOG-13 (QA #792): na aba (sem onBack) o Voltar do sistema fecha a sheet primeiro, em vez de sair do app. */
    @Test fun systemBackClosesTheSheetFirstEvenOnTheTab() = runComposeUiTest {
        desktopBackHandler = null
        val started = mutableListOf<FreeMatchSetup>()
        open(listOf("sarah"), started)
        onNodeWithText("Motor de xadrez").assertExists()
        val back = checkNotNull(desktopBackHandler) { "Back must be handled while the sheet is open" }
        back()
        waitForIdle()
        onNodeWithText("Motor de xadrez").assertDoesNotExist()
        onNodeWithText("Começar a partida").assertExists()
        assertEquals(0, started.size)
        assertNull(desktopBackHandler) // sheet fechada: o Back volta ao app (sai/volta de aba)
    }

    /** AC-JOG-13 (QA #792): a linha do tutor mostra o Elo efetivo da dificuldade, não o fixo. */
    @Test fun tutorRowShowsTheEffectiveEloForTheDifficulty() = runComposeUiTest {
        val started = mutableListOf<FreeMatchSetup>()
        open(listOf("sarah"), started)
        onNodeWithText("Elo 200").assertExists() // Médio
        onNodeWithText("Fácil").performClick()
        onNodeWithText("Elo 100").assertExists()
        onNodeWithText("Difícil").performClick()
        onNodeWithText("Elo 300").assertExists()
    }
}

/** AC-JOG-13 (QA #792): a partida com tutor escolhido no Jogo livre usa o aviso do Jogo livre, não o da jornada. */
class FreeMatchNoticeTest {
    @Test fun freeMatchWithTutorUsesTheFreeNotice() {
        assertEquals(app.chesstier.ui.MatchNotice.Kind.Free, app.chesstier.ui.MatchNotice.of("sarah", free = true, gameActive = true, noMoves = true))
    }

    @Test fun journeyChallengeKeepsItsNotice() {
        assertEquals(app.chesstier.ui.MatchNotice.Kind.Challenge, app.chesstier.ui.MatchNotice.of("sarah", free = false, gameActive = true, noMoves = true))
    }

    @Test fun noNoticeAfterTheFirstMoveOrWithoutTutor() {
        assertEquals(app.chesstier.ui.MatchNotice.Kind.None, app.chesstier.ui.MatchNotice.of("sarah", free = true, gameActive = true, noMoves = false))
        assertEquals(app.chesstier.ui.MatchNotice.Kind.None, app.chesstier.ui.MatchNotice.of(null, free = true, gameActive = true, noMoves = true))
    }
}

package app.chesstier.ui.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.chesstier.TrainingFacade
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.TopicReason
import app.chesstier.academy.TouchedSelection
import app.chesstier.academy.TouchedTopic
import app.chesstier.academy.TouchedTopics
import app.chesstier.board.MockChessnutBoard
import app.chesstier.navigation.Destination
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-ACA-28: the Treino livre section of touched subjects: rows, "ver mais", the tap going to the subject, and the screen as before without it. */
@OptIn(ExperimentalTestApi::class)
class TouchedTopicsSectionTest {
    private fun tactic(key: String, name: String, at: Long) =
        TouchedTopic(AcademyAreaId.TACTICS, name, TopicReason.KnowledgePresented, Destination.AcademyTacticsPlay("theme:$key"), at, themeKey = key)

    private val opening = TouchedTopic(
        AcademyAreaId.OPENINGS, "Abertura Italiana (Giuoco Piano)", TopicReason.PlayedInGames(4, 10), Destination.OpeningTrain("italiana", "pianissimo"), 9,
    )

    private fun facade() = runBlocking { TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also { it.initialize() } }

    @Test fun `AC-ACA-28 a tap opens the subject's own destination`() = runScreenTest {
        val opened = mutableListOf<Destination.FullScreen>()
        val selection = TouchedTopics.select(listOf(opening, tactic("fork", "Garfo", 5)))
        setContent { ChessTierTheme { PaperBackground { TouchedTopicsSection(selection, { opened += it }) } } }
        onNodeWithTag(topicRowTag(opening)).performClick()
        onNodeWithTag(topicRowTag(tactic("fork", "Garfo", 5))).performClick()
        assertEquals(listOf(Destination.OpeningTrain("italiana", "pianissimo"), Destination.AcademyTacticsPlay("theme:fork")), opened)
        onNodeWithText("Em 4 das suas últimas 10 partidas.").assertExists()
        onNodeWithText("Garfo").assertExists() // the Academia's own name of the theme
    }

    @Test fun `AC-ACA-28 more than six shows six and a row with the amount that opens the rest`() = runScreenTest {
        val many = (1..8).map { tactic("t$it", "Tema $it", 100L - it) }
        val selection = TouchedTopics.select(many)
        setContent { ChessTierTheme { PaperBackground { TouchedTopicsSection(selection, {}) } } }
        onAllNodesWithTag(TOUCHED_TOPICS_TAG).assertCountEquals(1)
        onNodeWithText("Ver mais 2 assuntos").assertExists()
        onNodeWithText("Tema 7").assertDoesNotExist()
        onNodeWithTag(TOUCHED_MORE_TAG).performClick()
        onNodeWithText("Tema 8").assertExists()
        onNodeWithText("Ver menos").assertExists()
    }

    @Test fun `AC-ACA-28 one left over says assunto in the singular`() = runScreenTest {
        val selection = TouchedTopics.select((1..7).map { tactic("t$it", "Tema $it", 100L - it) })
        setContent { ChessTierTheme { PaperBackground { TouchedTopicsSection(selection, {}) } } }
        onNodeWithText("Ver mais 1 assunto").assertExists()
    }

    @Test fun `AC-ACA-28 without topics the Treino livre is as it was`() = runScreenTest {
        val facade = facade()
        setContent { ChessTierTheme { PaperBackground { MistakeReviewScreen(facade, onBack = {}, onPlay = {}, topics = null) } } }
        onAllNodesWithText("Assuntos que você já tocou").assertCountEquals(0)
        onNodeWithText("Nenhum erro por aqui ainda").assertExists()
        onNodeWithText("O Treino livre é a revisão dos seus erros.", substring = true).assertExists()
    }

    @Test fun `AC-ACA-28 topics without mistakes show the section and a no-mistakes text that does not contradict it`() = runScreenTest {
        val facade = facade()
        val selection = TouchedTopics.select(listOf(opening))
        setContent { ChessTierTheme { PaperBackground { MistakeReviewScreen(facade, onBack = {}, onPlay = {}, topics = selection) } } }
        onNodeWithText("Assuntos que você já tocou").assertExists()
        onNodeWithText("Nenhum erro por aqui ainda").assertExists()
        onNodeWithText("treine os assuntos acima.", substring = true).assertExists()
        onAllNodesWithText("O Treino livre é a revisão dos seus erros.", substring = true).assertCountEquals(0)
    }

    @Test fun `AC-ACA-28 an empty selection draws nothing`() = runScreenTest {
        setContent { ChessTierTheme { PaperBackground { TouchedTopicsSection(TouchedSelection(emptyList(), emptyList()), {}) } } }
        onAllNodesWithTag(TOUCHED_TOPICS_TAG).assertCountEquals(0)
    }
}

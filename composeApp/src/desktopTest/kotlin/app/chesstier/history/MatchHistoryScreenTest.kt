package app.chesstier.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.chesstier.data.GameRecord
import app.chesstier.data.PlayerProfile
import app.chesstier.engagement.UtcOffset
import app.chesstier.home.HomeUiState
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.LessonProgress
import app.chesstier.platform.epochMillisOfIso
import app.chesstier.platform.isoTimestamp
import app.chesstier.review.ReviewAvailability
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.history.MatchHistoryContent
import app.chesstier.ui.history.MatchReplayContent
import app.chesstier.ui.history.ReplayReviewState
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** AC-PAR-06 (histórico de partidas) e AC-PAR-07 (rever uma partida lance a lance) na tela. */
@OptIn(ExperimentalTestApi::class)
class MatchHistoryScreenTest {
    private val dayMs = 86_400_000L
    private val today = checkNotNull(epochMillisOfIso("2026-12-24T00:00:00Z")) / dayMs
    private val utc = UtcOffset { 0L }
    private val scholar = "1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 4. Qxf7#"

    private fun game(id: String, daysAgo: Int, result: String, color: String = "white", opponentId: String? = null, mode: String = "free", lesson: Int? = null, pgn: String = scholar) =
        GameRecord(
            id = id, playedAt = isoTimestamp((today - daysAgo) * dayMs + 15 * 3_600_000L), result = result, pgn = pgn, userColor = color,
            engineElo = 700, opponentId = opponentId, free = mode == "free", mode = mode, lessonNumber = lesson,
        )

    private val games = listOf(
        game("win-today", 0, "1-0", opponentId = "raffi", mode = "lesson", lesson = 13),
        game("draw-today", 0, "1/2-1/2", color = "black"),
        game("win-yesterday", 1, "1-0", opponentId = "sarah", mode = "challenge"),
        game("loss-old", 9, "0-1"),
    )

    private fun state(filter: MatchFilter = MatchFilter.ALL, records: List<GameRecord> = games) = MatchHistory.of(records, filter, today, utc)

    @Test fun acPar06AnEmptyHistoryInvitesToPlay() = runScreenTest {
        var played = 0
        setContent { ChessTierTheme(night = false) { PaperBackground { MatchHistoryContent(state(records = emptyList()), {}, {}, { played++ }) } } }
        onNodeWithText("Revisar partidas").assertExists()
        onNodeWithText("Jogue uma partida até o fim e ela fica guardada aqui.").assertExists()
        assertEquals(0, onAllNodesWithTag("history-stats").fetchSemanticsNodes().size)
        onNodeWithText("Iniciar Jogo Livre").performClick()
        assertEquals(1, played)
    }

    @Test fun acPar06GamesComeByDayWithResultOpponentAndTheNumbersOfTheHeader() = runScreenTest {
        setContent { ChessTierTheme(night = false) { PaperBackground { MatchHistoryContent(state(), {}, {}, {}) } } }
        onNodeWithText("4 partidas", substring = true).assertExists()
        onNodeWithText("aproveitamento de 63%", substring = true).assertExists() // 2 wins and a draw in 4 games: 2,5 of 4
        onNodeWithText("VITÓRIAS").assertExists(); onNodeWithText("EMPATE").assertExists(); onNodeWithText("DERROTA").assertExists() // one game reads in the singular
        listOf("HOJE", "ONTEM", "15/12").forEach { onNodeWithText(it).assertExists() }
        onNodeWithText("Lição 13 · Raffi").assertExists()
        onNodeWithText("Desafio da Sarah").assertExists()
        assertEquals(2, onAllNodesWithText("Jogo livre · motor 700").fetchSemanticsNodes().size)
        onNodeWithTag("history-row-win-today").assertHeightIsAtLeast(48.dp)
    }

    @Test fun acPar06AFilterKeepsOnlyThatResultAndTheHeaderStaysWhole() = runScreenTest {
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    var filter by remember { mutableStateOf(MatchFilter.ALL) }
                    MatchHistoryContent(state(filter), { filter = it }, {}, {})
                }
            }
        }
        onNodeWithTag("history-filter-losses").performScrollTo().performClick()
        waitForIdle()
        assertEquals(1, onAllNodesWithTag("history-row-loss-old").fetchSemanticsNodes().size)
        listOf("win-today", "draw-today", "win-yesterday").forEach { assertEquals(0, onAllNodesWithTag("history-row-$it").fetchSemanticsNodes().size, it) }
        onNodeWithText("4 partidas", substring = true).assertExists() // the numbers of the header are of every game, not of the filter
        onNodeWithTag("history-filter-all").performScrollTo().performClick()
        waitForIdle()
        assertEquals(1, onAllNodesWithTag("history-row-win-today").fetchSemanticsNodes().size)
    }

    @Test fun acPar06TappingAGameOpensIt() = runScreenTest {
        val opened = mutableListOf<String>()
        setContent { ChessTierTheme(night = false) { PaperBackground { MatchHistoryContent(state(), {}, { opened += it }, {}) } } }
        onNodeWithTag("history-row-win-yesterday").performScrollTo().performClick()
        assertEquals(listOf("win-yesterday"), opened)
    }

    @Test fun acPar06TheHomeShowsTheHistoryOnlyAfterTheFirstGame() = runScreenTest {
        var opened = 0
        var last by mutableStateOf<GameRecord?>(null)
        fun home() = HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 300), JourneyProgress(), last, LessonProgress())
        val actions = HomeHubActions({}, {}, {}, {}, onHistory = { opened++ })
        var stats by mutableStateOf<MatchStats?>(null)
        setContent { ChessTierTheme(night = false) { PaperBackground { HomeHubContent(home(), actions, history = stats) } } }
        assertEquals(0, onAllNodesWithTag("home-history").fetchSemanticsNodes().size, "no row before the first finished game")
        stats = state().stats; last = games.first()
        waitForIdle()
        assertEquals(1, onAllNodesWithText("Revisar partidas").fetchSemanticsNodes().size, "one row, as in the Penpot (5d)")
        onNodeWithText("Última: vitória contra Raffi · 7 lances").assertExists()
        onNodeWithTag("home-history").performScrollTo().performClick()
        assertEquals(1, opened)
    }

    // --- AC-PAR-07 ---

    private fun ReplayOf(record: GameRecord, review: ReplayReviewState, onReview: () -> Unit = {}, onRetry: () -> Unit = {}, startPly: Int? = null): @androidx.compose.runtime.Composable () -> Unit = {
        ChessTierTheme(night = false) {
            MatchReplayContent(assertNotNull(MatchHistory.entryOf(record)), MatchReplay.of(record), review, onReview, onRetry, startPly)
        }
    }

    private val moments = ReplayReviewState(ReviewAvailability.MOMENTS, moments = 2, withTutor = true)

    @Test fun acPar07TheGameOpensOnItsEndAndWalksMoveByMove() = runScreenTest {
        setContent(ReplayOf(games.first(), moments))
        onNodeWithText("Lição 13 · Raffi").assertExists()
        onNodeWithTag("replay-position").assertTextEquals("Posição final")
        onNodeWithText("Dh5").performScrollTo().performClick() // 3. Dh5 is the fifth half-move
        waitForIdle()
        onNodeWithTag("replay-position").assertTextEquals("Lance 5 de 7")
        onNodeWithText("e4").performScrollTo().performClick()
        waitForIdle()
        onNodeWithTag("replay-position").assertTextEquals("Lance 1 de 7")
    }

    @Test fun acPar15TheHeaderAndTheMoveBarCountTheSameMoves() = runScreenTest {
        // AC-PAR-15 (#1010): the scholar's mate has seven half-moves; the header said 4 while the bar said "Lance 5 de 7".
        setContent(ReplayOf(games.first(), moments, startPly = 5))
        onNodeWithTag("replay-position").assertTextEquals("Lance 5 de 7")
        onNode(hasText("7 lances", substring = true)).assertExists()
        assertEquals(0, onAllNodes(hasText("4 lances", substring = true)).fetchSemanticsNodes().size)
    }

    @Test fun acPar07TheReviewOfThatGameIsOneTapAway() = runScreenTest {
        var reviewed = 0
        setContent(ReplayOf(games.first(), moments, onReview = { reviewed++ }))
        onNodeWithText("2 lances-chave para rever").assertExists()
        onNodeWithTag("replay-review").assertTextEquals("Revisar com o tutor").performScrollTo().performClick()
        assertEquals(1, reviewed)
    }

    @Test fun acPar07ACleanGameSaysSoAndAnUnanalysedOneOffersToTryAgain() = runScreenTest {
        var state by mutableStateOf(ReplayReviewState(ReviewAvailability.CLEAN, 0, withTutor = false))
        var retried = 0
        setContent { ReplayOf(games[1], state, onRetry = { retried++ })() }
        onNodeWithTag("replay-clean").assertTextEquals("Partida limpa, nada a revisar.")
        assertEquals(0, onAllNodesWithTag("replay-review").fetchSemanticsNodes().size)
        state = ReplayReviewState(ReviewAvailability.UNAVAILABLE, 0, withTutor = false)
        waitForIdle()
        onNodeWithTag("replay-analysis-retry").assertTextEquals("Tentar de novo").performScrollTo().performClick()
        assertEquals(1, retried)
    }

    @Test fun acPar07AGameWhoseMovesCannotBeReplayedSaysSo() = runScreenTest {
        val broken = game("broken", 0, "1-0", pgn = "1. e4 e5 2. Ke3")
        setContent(ReplayOf(broken, ReplayReviewState(ReviewAvailability.UNAVAILABLE, 0, withTutor = false)))
        onNodeWithTag("replay-unavailable").assertExists()
        assertEquals(0, onAllNodesWithTag("replay-board").fetchSemanticsNodes().size)
    }
}

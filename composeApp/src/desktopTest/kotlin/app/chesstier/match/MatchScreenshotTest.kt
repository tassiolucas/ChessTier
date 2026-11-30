package app.chesstier.match

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.match.MatchContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Match screen (redesign 2f/2g): day, night, thinking pose, navigated history and the bubble "▼". */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class MatchScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val moves = listOf("e4", "e5", "Nf3", "Nc6", "Bb5")
    private val afterBb5 = "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3"

    private fun state(fen: String, active: Boolean = true) =
        MatchUiState.of(2, "Raffi", PlayerColor.WHITE, active, fen, whiteMs = 582_000, blackMs = 541_000, moves = moves)

    private fun shoot(
        name: String,
        night: Boolean,
        state: MatchUiState,
        cursor: HistoryCursor = HistoryCursor(moves.size),
        pages: List<String> = listOf("Cuidado com o [[centro]] do tabuleiro."),
        placement: String = ChessGame.fromFen(afterBb5).placement,
    ): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    MatchContent(state, pages, cursor, gameOver = false, onBack = {}, onMenu = {}, onNavigate = {}) {
                        ChessBoardView(placement, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        val bytes = try {
            var image = scene.render(0)
            for (frame in 1..40) {
                Thread.sleep(50)
                image.close()
                image = scene.render(frame * 50_000_000L)
            }
            (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes.also { image.close() }
        } finally {
            scene.close()
        }
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun dayAndNightDiffer() {
        val day = shoot("match-day", false, state(afterBb5))
        val night = shoot("match-night", true, state(afterBb5))
        assertTrue(day.isNotEmpty() && night.isNotEmpty())
        assertFalse(day.contentEquals(night))
    }

    @Test
    fun thinkingPoseAndRunningClockChangeTheScreen() {
        val myTurn = state("r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 3 3")
        val thinking = state(afterBb5)
        assertFalse(shoot("match-turn", false, myTurn).contentEquals(shoot("match-thinking", false, thinking)))
    }

    @Test
    fun navigatedHistoryShowsAnotherPosition() {
        val live = shoot("match-live", false, state(afterBb5))
        val past = HistoryCursor(moves.size).navigateTo(2)
        val back = shoot("match-history", false, state(afterBb5), past, listOf("Revendo."), placementAtPly(moves, 2)!!)
        assertFalse(live.contentEquals(back))
    }

    @Test
    fun bubbleShowsMoreMarkerWhenThereAreTwoPages() {
        val one = shoot("match-bubble-one", false, state(afterBb5), pages = listOf("Primeira."))
        val two = shoot("match-bubble-more", false, state(afterBb5), pages = listOf("Primeira.", "Segunda."))
        assertFalse(one.contentEquals(two))
    }

    @Test
    fun challengeNoticeShowsLevelAndAdjustmentRule() {
        val notice = "Desafio contra Sarah · nível 0–400 · a força se ajusta conforme a partida. Vença para conquistar o andar."
        val empty = MatchUiState.of(1, "Sarah", PlayerColor.WHITE, true, ChessGame.STARTING_FEN, 600_000, 600_000, emptyList())
        val plain = shoot("match-start-plain", false, empty, HistoryCursor(0), listOf("Sua vez."), ChessGame.STARTING_PLACEMENT)
        val withNotice = shoot("match-challenge-notice", false, empty, HistoryCursor(0), listOf(notice), ChessGame.STARTING_PLACEMENT)
        assertFalse(plain.contentEquals(withNotice))
        assertNotNull(Res.allStringResources["match_challenge_notice"])
    }

    @Test
    fun matchStringsExist() {
        listOf(
            "match_plate", "match_you", "match_turn_white", "match_turn_black", "match_waiting", "match_over",
            "match_menu_hint", "match_menu_takeback", "match_menu_connect", "match_menu_disconnect",
        ).forEach { assertNotNull(Res.allStringResources[it], "missing string resource $it") }
    }

    /** Issue #243: Sarah's real portrait replaces the dashed placeholder, by pose, day and night. */
    @Test
    fun sarahPortraitShowsByPoseDayAndNight() {
        fun sarah(fen: String) = MatchUiState.of(1, "Sarah", PlayerColor.WHITE, true, fen, whiteMs = 582_000, blackMs = 541_000, moves = moves)
        val idleFen = "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 3 3"
        val idle = shoot("match-sarah-idle-day", false, sarah(idleFen))
        val thinking = shoot("match-sarah-thinking-day", false, sarah(afterBb5))
        val night = shoot("match-sarah-thinking-night", true, sarah(afterBb5))
        val placeholder = shoot("match-raffi-thinking-day", false, state(afterBb5))
        assertFalse(idle.contentEquals(thinking))
        assertFalse(thinking.contentEquals(night))
        assertFalse(thinking.contentEquals(placeholder))
    }
}

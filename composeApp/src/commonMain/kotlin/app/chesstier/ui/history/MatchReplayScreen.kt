package app.chesstier.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.MoveHighlight
import app.chesstier.TrainingFacade
import app.chesstier.academy.openings.PortugueseNotation
import app.chesstier.chess.BoardOrientation
import app.chesstier.data.GameRecord
import app.chesstier.game.PlayerColor
import app.chesstier.history.MatchEntry
import app.chesstier.history.MatchHistory
import app.chesstier.history.MatchReplay
import app.chesstier.resources.*
import app.chesstier.review.ReviewAvailability
import app.chesstier.ui.BoardColumn
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.FullScreenFrame
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.kit.MoveBar
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What the review of the game offers; the screen only draws it. */
data class ReplayReviewState(val availability: ReviewAvailability, val moments: Int, val withTutor: Boolean)

/**
 * A game of the history, stepped through move by move (AC-PAR-07), with the way into its review. Opens on the final position:
 * how the game ended is the first thing to see; the move bar walks back from there.
 */
@Composable
fun MatchReplayScreen(facade: TrainingFacade, recordId: String, onBack: () -> Unit, onReview: (GameRecord) -> Unit) {
    val games by facade.recentGames.collectAsState()
    val record = games.firstOrNull { it.id == recordId }
    val entry = remember(record) { record?.let(MatchHistory::entryOf) }
    FullScreenFrame(onBack) {
        if (record == null || entry == null) {
            Text(stringResource(Res.string.replay_missing), Modifier.padding(16.dp).testTag("replay-missing"), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
            return@FullScreenFrame
        }
        val replay = remember(record) { MatchReplay.of(record) }
        // The engine net may land (or "Tentar de novo" run) while the screen is open: the availability is read again then.
        val refreshed by facade.reviewRefreshed.collectAsState()
        var retried by remember(recordId) { mutableStateOf(0) }
        val review = remember(record, refreshed, retried) {
            ReplayReviewState(facade.reviewAvailability(record), record.keyMoments.count { it.byPlayer }, withTutor = !record.free)
        }
        val scope = rememberCoroutineScope()
        MatchReplayContent(
            entry, replay, review,
            onReview = { onReview(record) },
            onRetry = { scope.launch { facade.retryReviewAnalysis(record); retried++ } },
        )
    }
}

@Composable
fun MatchReplayContent(
    entry: MatchEntry, replay: MatchReplay?, review: ReplayReviewState, onReview: () -> Unit, onRetry: () -> Unit,
    /** Test hook: the ply the screen opens on; null = the final position. */
    startPly: Int? = null,
) {
    val colors = ChessTier.colors
    var ply by rememberSaveable(entry.id) { mutableStateOf(startPly ?: replay?.plies ?: 0) }
    // Padding on every side, as the tactics screens: in landscape the back arrow goes to the side and nothing else keeps the board off the top edge.
    BoardColumn(Modifier.padding(16.dp).testTag("match-replay")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutcomeSquare(entry.outcome)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(matchTitle(entry), style = ChessTier.type.action.copy(fontSize = 20.sp, color = colors.ink))
                Text(matchDetail(entry), style = ChessTier.type.speech.copy(fontSize = 15.sp, lineHeight = 20.sp, color = colors.support))
            }
        }
        if (replay == null) {
            Text(stringResource(Res.string.replay_unavailable), style = ChessTier.type.speech.copy(color = colors.support), modifier = Modifier.testTag("replay-unavailable"))
        } else {
            val position = positionLabel(ply, replay.plies)
            val boardLabel = stringResource(Res.string.replay_board_a11y, position)
            Box(Modifier.board().hairline(colors.ink).semantics { contentDescription = boardLabel }) {
                ChessBoardView(
                    placement = replay.fenAt(ply).substringBefore(' '),
                    userColor = if (entry.playedWhite) PlayerColor.WHITE else PlayerColor.BLACK,
                    orientation = BoardOrientation.Normal,
                    highlight = replay.lastMoveAt(ply)?.let { MoveHighlight(it.first, it.second, awaitingBoard = false) },
                    // No aspect ratio of its own: in landscape the column gives the board its height, and a width-first square overflowed it.
                    modifier = Modifier.fillMaxWidth().testTag("replay-board"),
                )
            }
            Text(position, style = ChessTier.type.plate.copy(color = colors.support), modifier = Modifier.testTag("replay-position"))
            val moves = remember(replay) { replay.sans.map(PortugueseNotation::fromSan) }
            MoveBar(moves, ply, onNavigate = { ply = it.coerceIn(0, replay.plies) })
        }
        ReviewEntry(review, onReview, onRetry)
    }
}

@Composable
private fun positionLabel(ply: Int, plies: Int): String = when (ply) {
    0 -> stringResource(Res.string.replay_position_start)
    plies -> stringResource(Res.string.replay_position_end)
    else -> stringResource(Res.string.replay_position_move, ply, plies)
}

/** The way into the review, or why there is none: a clean game says so, a game without analysis offers to try again. */
@Composable
private fun ReviewEntry(review: ReplayReviewState, onReview: () -> Unit, onRetry: () -> Unit) {
    val colors = ChessTier.colors
    when (review.availability) {
        ReviewAvailability.MOMENTS -> {
            if (review.moments > 0) Text(
                if (review.moments == 1) stringResource(Res.string.replay_review_count_one) else stringResource(Res.string.replay_review_count_many, review.moments),
                style = ChessTier.type.speech.copy(color = colors.support, fontSize = 15.sp, lineHeight = 20.sp),
            )
            DsButton(
                stringResource(if (review.withTutor) Res.string.replay_review else Res.string.replay_review_free), onReview,
                Modifier.fillMaxWidth().testTag("replay-review"), primary = true,
            )
        }
        ReviewAvailability.CLEAN ->
            Text(stringResource(Res.string.review_clean_game), style = ChessTier.type.plate.copy(color = colors.support), modifier = Modifier.testTag("replay-clean"))
        ReviewAvailability.UNAVAILABLE -> {
            Text(stringResource(Res.string.review_analysis_unavailable), style = ChessTier.type.plate.copy(color = colors.support), modifier = Modifier.testTag("replay-analysis-unavailable"))
            DsButton(stringResource(Res.string.review_analysis_retry), onRetry, Modifier.fillMaxWidth().testTag("replay-analysis-retry"))
        }
    }
}

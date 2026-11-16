package app.chesstier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.insight.Concept
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private enum class ReviewPhase { LOADING, PLAYING, DONE }

/** Review session (7b): the due positions of one theme (or all), one after the other, on the existing PuzzleSession. */
@Composable
fun FreePlayReviewScreen(facade: TrainingFacade, concept: Concept?, onFinish: () -> Unit) {
    val colors = ChessTier.colors
    val scope = rememberCoroutineScope()
    val run by facade.puzzleRun.collectAsState()
    // The queue size is fixed when the session opens, so "Posição 3 de 9" does not shrink as positions are solved.
    val total = remember(concept) { facade.reviewThemes().filter { concept == null || it.concept == concept }.sumOf { it.due.size } }
    var position by remember(concept) { mutableIntStateOf(1) }
    var phase by remember(concept) { mutableStateOf(ReviewPhase.LOADING) }
    var wrong by remember { mutableStateOf(false) }
    LaunchedEffect(concept) {
        if (facade.puzzleRun.value == null) phase = if (facade.startReview(concept)) ReviewPhase.PLAYING else ReviewPhase.DONE
        else phase = ReviewPhase.PLAYING
    }
    DisposableEffect(Unit) { onDispose { scope.launch { facade.endPuzzle() } } }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(Res.string.review_plate, concept?.let { themeName(it) }?.uppercase() ?: stringResource(Res.string.review_all)),
            Modifier.fillMaxWidth(), style = ChessTier.type.plate.copy(color = colors.support), textAlign = TextAlign.Center,
        )
        val current = run
        if (phase == ReviewPhase.DONE || (phase == ReviewPhase.PLAYING && current == null)) {
            Text(stringResource(if (total == 0) Res.string.review_empty else Res.string.review_done_title), style = ChessTier.type.speech.copy(fontSize = 30.sp, color = colors.ink))
            if (total > 0) Text(stringResource(Res.string.review_done_text), style = ChessTier.type.speech.copy(fontSize = 16.sp, color = colors.support))
            ReviewButton(stringResource(Res.string.review_back), onFinish)
            return@Column
        }
        if (current == null) return@Column
        Text(stringResource(Res.string.review_position, position, total), style = ChessTier.type.speech.copy(fontSize = 30.sp, color = colors.ink))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 1..total) Column(Modifier.weight(1f).height(8.dp).background(if (i <= position) colors.ink else colors.line)) {}
        }
        val game = remember(current.fen) { ChessGame.fromFen(current.fen) }
        val white = game.fen().split(' ').getOrNull(1) != "b"
        Text(stringResource(if (white) Res.string.review_turn_white else Res.string.review_turn_black), style = ChessTier.type.speech.copy(fontSize = 16.sp, color = colors.support))
        val interaction = remember(current.fen, current.solved) {
            BoardInteraction(
                canPick = { sq -> !current.solved && game.pieceAt(sq)?.let { it.isUpperCase() == white } == true },
                targetsFrom = { sq -> game.legalMoves().filter { it.from == sq }.map { it.to }.toSet() },
                onMove = { from, to ->
                    val promo = game.promotionChoices(from, to).firstOrNull { it.lowercaseChar() == 'q' }
                    scope.launch { wrong = facade.puzzleMove(from + to + (promo?.lowercaseChar() ?: "")) == PuzzleAttempt.Wrong }
                },
            )
        }
        val hint = current.hint
        val hintThemes = (hint as? PuzzleHint.Theme)?.concepts?.map { themeName(it).lowercase() }?.joinToString().orEmpty()
        ChessBoardView(
            placement = game.placement,
            userColor = if (white) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = null,
            highlight = null,
            hintArrow = (hint as? PuzzleHint.FullMove)?.let { it.move.from to it.move.to },
            interaction = interaction,
            modifier = Modifier.fillMaxWidth(),
        )
        when {
            current.solved -> {
                val title = if (current.hintsUsed > 0) Res.string.review_right_hint else Res.string.review_right
                Column(Modifier.fillMaxWidth().background(colors.bubble).hairline(colors.ink).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(title), style = ChessTier.type.action.copy(fontSize = 18.sp, color = colors.ink))
                    Text(stringResource(Res.string.review_right_text), style = ChessTier.type.speech.copy(fontSize = 15.sp, color = colors.support))
                }
                ReviewButton(stringResource(Res.string.review_next), {
                    scope.launch {
                        facade.endPuzzle()
                        wrong = false
                        if (facade.startReview(concept)) position++ else phase = ReviewPhase.DONE
                    }
                })
            }
            else -> {
                val message = when {
                    wrong -> stringResource(Res.string.review_wrong)
                    hint is PuzzleHint.FromSquare -> stringResource(Res.string.lesson_puzzle_hint_piece, hint.square)
                    hint is PuzzleHint.Theme -> stringResource(Res.string.lesson_puzzle_hint_theme, hintThemes)
                    else -> null
                }
                if (message != null) Column(Modifier.fillMaxWidth().background(colors.bubble).hairline(colors.ink).padding(16.dp)) {
                    Text(stringResource(Res.string.review_hint_label), style = ChessTier.type.plate.copy(color = colors.support))
                    Text(message, style = ChessTier.type.speech.copy(fontSize = 16.sp, color = colors.ink))
                }
                Text(
                    stringResource(Res.string.review_hint_button),
                    Modifier.fillMaxWidth().hairline(colors.ink).heightIn(min = 48.dp).clickable(role = Role.Button) { facade.puzzleHint() }.padding(12.dp),
                    style = ChessTier.type.action.copy(fontSize = 16.sp, color = colors.ink), textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ReviewButton(label: String, onClick: () -> Unit) {
    val colors = ChessTier.colors
    Text(
        label,
        Modifier.fillMaxWidth().background(colors.ink).heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        style = ChessTier.type.action.copy(fontSize = 17.sp, color = colors.background), textAlign = TextAlign.Center,
    )
}

package app.chesstier.academy.notation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.resources.*
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import org.jetbrains.compose.resources.stringResource

private const val EMPTY_BOARD = "8/8/8/8/8/8/8/8"
private val FILES = "abcdefgh"

/** List of the course: exercises grouped by topic, done ones marked; a tap opens the exercise. */
@Composable
fun NotationCourseScreen(progress: NotationProgressStore, onOpen: (NotationExercise) -> Unit, modifier: Modifier = Modifier) {
    val c = ChessTier.colors
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(Res.string.academy_notation_card_title), style = MaterialTheme.typography.headlineMedium.copy(color = c.ink))
        Text(
            stringResource(Res.string.academy_notation_progress, progress.doneCount(), NotationCourse.exercises.size),
            style = MaterialTheme.typography.bodyMedium.copy(color = c.support),
        )
        NotationTopic.entries.forEach { topic ->
            Text(stringResource(topic.title), style = MaterialTheme.typography.titleMedium.copy(color = c.ink), modifier = Modifier.padding(top = 8.dp))
            NotationCourse.exercises.filter { NotationCourse.topicOf(it) == topic }.forEachIndexed { i, e ->
                val done = progress.isDone(e.id)
                Row(
                    Modifier.fillMaxWidth().border(HAIRLINE_WIDTH, c.ink).background(if (done) c.bubble else c.background)
                        .clickable(role = Role.Button) { onOpen(e) }.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(Res.string.academy_notation_exercise_n, i + 1), style = MaterialTheme.typography.bodyLarge.copy(color = c.ink))
                    if (done) Text("✓", style = MaterialTheme.typography.bodyLarge.copy(color = c.ink))
                }
            }
        }
    }
}

private val NotationTopic.title
    get() = when (this) {
        NotationTopic.Squares -> Res.string.academy_notation_topic_squares
        NotationTopic.Moves -> Res.string.academy_notation_topic_moves
        NotationTopic.Specials -> Res.string.academy_notation_topic_specials
    }

/** One exercise: the board answers (tap a square, play a move) or three or four options; [onSolved] after the right answer. */
@Composable
fun NotationExerciseScreen(exercise: NotationExercise, onSolved: () -> Unit, modifier: Modifier = Modifier) {
    var wrong by remember(exercise.id) { mutableStateOf(false) }
    var solved by remember(exercise.id) { mutableStateOf(false) }
    fun answer(a: NotationAnswer) {
        if (solved) return
        if (exercise.isCorrect(a)) { solved = true; wrong = false } else wrong = true
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(prompt(exercise), style = MaterialTheme.typography.headlineSmall.copy(color = ChessTier.colors.ink))
        when (exercise) {
            is TapSquare -> Box {
                ChessBoardView(placement = EMPTY_BOARD, userColor = null, orientation = null, highlight = null, modifier = Modifier.fillMaxWidth())
                SquareGrid { answer(NotationAnswer.Square(it)) }
            }
            is PlayMove -> PlayMoveBoard(exercise, enabled = !solved) { answer(NotationAnswer.Played(it)) }
            is ChooseNotation -> {
                ChessBoardView(
                    placement = ChessGame.fromFen(exercise.fen).fen().substringBefore(' '), userColor = null, orientation = null, highlight = null,
                    hintArrow = exercise.move.from to exercise.move.to, modifier = Modifier.fillMaxWidth(),
                )
                exercise.options.forEachIndexed { i, option -> OptionRow(option) { answer(NotationAnswer.Choice(i)) } }
            }
        }
        if (solved) {
            Text(stringResource(Res.string.academy_notation_right), style = MaterialTheme.typography.titleMedium)
            ChessButton(stringResource(Res.string.academy_notation_next), ButtonKind.Primary, onSolved, Modifier.fillMaxWidth())
        } else if (wrong) {
            Text(stringResource(Res.string.academy_notation_wrong), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun prompt(e: NotationExercise): String = when (e) {
    is TapSquare -> stringResource(Res.string.academy_notation_prompt_tap, e.target)
    is PlayMove -> stringResource(Res.string.academy_notation_prompt_play, e.san)
    is ChooseNotation -> stringResource(Res.string.academy_notation_prompt_choose)
}

/** Transparent 8x8 grid laid over the board (white at the bottom); each cell reports its square name. */
@Composable
private fun SquareGrid(onTap: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().aspectRatio(1f)) {
        for (rank in 8 downTo 1) Row(Modifier.weight(1f).fillMaxWidth()) {
            for (file in FILES) {
                val square = "$file$rank"
                Box(Modifier.weight(1f).fillMaxSize().semantics { contentDescription = square }.clickable(role = Role.Button) { onTap(square) })
            }
        }
    }
}

@Composable
private fun PlayMoveBoard(e: PlayMove, enabled: Boolean, onPlayed: (Move) -> Unit) {
    val game = remember(e.fen) { ChessGame.fromFen(e.fen) }
    val white = e.fen.split(" ").getOrNull(1) != "b"
    val interaction = remember(e.id, enabled) {
        BoardInteraction(
            canPick = { sq -> enabled && game.pieceAt(sq)?.isUpperCase() == white },
            targetsFrom = { from -> game.legalMoves().filter { it.from == from }.map { it.to }.toSet() },
            // Promotion is always to a queen here: the only promotion exercise is "e8=D".
            onMove = { from, to -> onPlayed(Move(from, to, if (game.promotionChoices(from, to).isNotEmpty()) 'q' else null)) },
        )
    }
    ChessBoardView(
        placement = game.fen().substringBefore(' '),
        userColor = if (white) app.chesstier.game.PlayerColor.WHITE else app.chesstier.game.PlayerColor.BLACK,
        orientation = null, highlight = null, interaction = interaction, modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OptionRow(text: String, onClick: () -> Unit) {
    val c = ChessTier.colors
    Box(Modifier.fillMaxWidth().border(HAIRLINE_WIDTH, c.ink).background(c.background).clickable(role = Role.Button, onClick = onClick).padding(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(color = c.ink))
    }
}

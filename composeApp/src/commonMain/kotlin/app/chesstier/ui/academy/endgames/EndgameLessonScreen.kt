package app.chesstier.ui.academy.endgames

import app.chesstier.ui.LocalSlideMs
import app.chesstier.ui.rememberHistoryWalk
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import app.chesstier.ui.BoardColumn
import app.chesstier.academy.TutorBands
import app.chesstier.academy.eloSpanText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.endgames.EndgameGoal
import app.chesstier.academy.endgames.EndgameJudge
import app.chesstier.academy.endgames.EndgameJudgement
import app.chesstier.academy.endgames.EndgameLesson
import app.chesstier.academy.endgames.EndgameSession
import app.chesstier.academy.endgames.EndgameStatus
import app.chesstier.chess.Move
import app.chesstier.endgame.EndgameOutcome
import app.chesstier.engine.EngineKind
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.resources.Res
import app.chesstier.resources.academy_endgames_engine_turn
import app.chesstier.resources.academy_endgames_goal_draw
import app.chesstier.resources.academy_endgames_goal_win
import app.chesstier.resources.academy_endgames_judge_draw_loss
import app.chesstier.resources.academy_endgames_judge_try_again
import app.chesstier.resources.academy_endgames_judge_win_draw
import app.chesstier.resources.academy_endgames_judge_win_loss
import app.chesstier.resources.academy_endgames_offline
import app.chesstier.resources.academy_endgames_restart
import app.chesstier.resources.academy_endgames_result_drawn_goal
import app.chesstier.resources.academy_endgames_result_drawn_miss
import app.chesstier.resources.academy_endgames_result_held
import app.chesstier.resources.academy_endgames_result_lost
import app.chesstier.resources.academy_endgames_result_won
import app.chesstier.resources.academy_endgames_why_heading
import app.chesstier.resources.academy_endgames_your_turn
import app.chesstier.match.HistoryCursor
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.kit.MoveBar
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val OPPONENT_DELAY_MS = 350L

private fun judgementText(j: EndgameJudgement.Worsened): StringResource? = when (j.from to j.to) {
    EndgameOutcome.WIN to EndgameOutcome.DRAW -> Res.string.academy_endgames_judge_win_draw
    EndgameOutcome.WIN to EndgameOutcome.LOSS -> Res.string.academy_endgames_judge_win_loss
    EndgameOutcome.DRAW to EndgameOutcome.LOSS -> Res.string.academy_endgames_judge_draw_loss
    else -> null
}

internal fun endgameSessionSaver(lesson: EndgameLesson, env: EndgamesEnvironment): Saver<EndgameSession, String> =
    Saver(save = { it.saved }, restore = { EndgameSession(lesson.fen, lesson.goal, EndgameJudge(env.oracle)).also { s -> s.restore(it) } })

/** One lesson: the theory, the start position and the game against the engine, with the tablebase judging each move. */
@Composable
fun EndgameLessonScreen(lesson: EndgameLesson, env: EndgamesEnvironment, onCompleted: () -> Unit, onTrain: (() -> Unit)? = null) {
    val colors = ChessTier.colors
    val scope = rememberCoroutineScope()
    // The game in progress is saved as its moves, so a font/theme/language change does not lose it (#609).
    val session = rememberSaveable(lesson.id, saver = endgameSessionSaver(lesson, env)) { EndgameSession(lesson.fen, lesson.goal, EndgameJudge(env.oracle)) }
    val engine = remember(lesson.id) { env.newEngine() }
    var tick by remember(lesson.id) { mutableIntStateOf(0) }
    var worsened by remember(lesson.id) { mutableStateOf<EndgameJudgement.Worsened?>(null) }
    var offline by remember(lesson.id) { mutableStateOf(false) }
    tick.let { /* read so the screen follows the session */ }
    var storedCursor by remember(lesson.id) { mutableStateOf(HistoryCursor()) }
    // Aligned with the move list in the same composition (a new move or a restart returns to the live position).
    val cursor = storedCursor.withMoveCount(session.sans.size)
    LaunchedEffect(session.sans.size) { storedCursor = cursor }
    // #773: a jump through the history animates every ply in between.
    val walk = rememberHistoryWalk(cursor.shownPly, session.sans.size)

    LaunchedEffect(lesson.id) {
        runCatching { engine.start(EngineSettings(kind = EngineKind.STOCKFISH, elo = 3190, skillLevel = 20, movetimeMs = 300)) }
    }
    LaunchedEffect(tick, lesson.id) {
        if (session.status == EndgameStatus.PLAYING && !session.playerToMove) {
            delay(OPPONENT_DELAY_MS)
            val reply = runCatching { engine.bestMove(session.game) }.getOrNull() ?: session.game.legalMoves().firstOrNull()
            reply?.let { session.applyOpponent(it); tick++ }
        }
    }
    LaunchedEffect(session.achieved) { if (session.achieved) onCompleted() }

    val playerWhite = lesson.playerIsWhite
    BoardColumn(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(lessonTitle.getValue(lesson.id)), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 30.sp, lineHeight = 34.sp))
        val goal = if (lesson.goal == EndgameGoal.WIN) Res.string.academy_endgames_goal_win else Res.string.academy_endgames_goal_draw
        Text("${eloSpanText(TutorBands.eloSpan(lesson.level.number..lesson.level.number))} · ${stringResource(goal)}", style = ChessTier.type.plate.copy(color = colors.support))
        Box(Modifier.board()) {
            androidx.compose.runtime.CompositionLocalProvider(LocalSlideMs provides walk.slideMs) {
            ChessBoardView(
                placement = if (cursor.isLive && walk.atRest) session.game.placement else session.placementAt(walk.shown),
                userColor = if (playerWhite) PlayerColor.WHITE else PlayerColor.BLACK,
                orientation = null,
                highlight = null,
                interaction = if (!cursor.isLive || !walk.atRest) null else BoardInteraction(
                    canPick = { sq -> session.playerToMove && session.game.pieceAt(sq)?.isUpperCase() == playerWhite },
                    targetsFrom = { from -> session.game.legalMoves().filter { it.from == from }.map { it.to }.toSet() },
                    onMove = { from, to ->
                        val promotes = session.game.pieceAt(from)?.lowercaseChar() == 'p' && (to[1] == '8' || to[1] == '1')
                        scope.launch {
                            val judgement = session.play(Move(from, to, if (promotes) 'q' else null))
                            worsened = judgement as? EndgameJudgement.Worsened
                            if (judgement is EndgameJudgement.Unknown) offline = true
                            tick++
                        }
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            }
        }
        MoveBar(session.sans, walk.shown, onNavigate = { ply -> storedCursor = cursor.navigateTo(ply) }, anchorPly = cursor.shownPly)
        StatusLine(session, lesson.goal)
        worsened?.let { w ->
            judgementText(w)?.let { text ->
                Column(Modifier.fillMaxWidth().background(colors.bubble).hairline(colors.accent, 2.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(text), style = ChessTier.type.action.copy(color = colors.ink))
                    Text(stringResource(Res.string.academy_endgames_judge_try_again), style = ChessTier.type.speech.copy(color = colors.support))
                }
            }
        }
        if (offline) Text(stringResource(Res.string.academy_endgames_offline), style = ChessTier.type.speech.copy(color = colors.support))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.academy_endgames_why_heading), style = ChessTier.type.plate.copy(color = colors.support))
            Text(stringResource(lessonWhy.getValue(lesson.id)), style = ChessTier.type.speech.copy(color = colors.ink))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Box(
                Modifier.background(colors.ink).clickable(role = Role.Button) { session.reset(); worsened = null; tick++ }.padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(Res.string.academy_endgames_restart), style = ChessTier.type.action.copy(color = colors.background)) }
        }
        onTrain?.let { app.chesstier.academy.training.TrainThemeButton(endgame = true, onClick = it, Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun StatusLine(session: EndgameSession, goal: EndgameGoal) {
    val text = when {
        session.status == EndgameStatus.WON -> Res.string.academy_endgames_result_won
        session.status == EndgameStatus.LOST -> Res.string.academy_endgames_result_lost
        session.status == EndgameStatus.DRAWN && goal == EndgameGoal.DRAW -> Res.string.academy_endgames_result_drawn_goal
        session.status == EndgameStatus.DRAWN -> Res.string.academy_endgames_result_drawn_miss
        session.achieved -> Res.string.academy_endgames_result_held
        session.playerToMove -> Res.string.academy_endgames_your_turn
        else -> Res.string.academy_endgames_engine_turn
    }
    Text(stringResource(text), style = ChessTier.type.action.copy(color = ChessTier.colors.ink))
}

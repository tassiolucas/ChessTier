package app.chesstier.academy.openings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.game.PlayerColor
import app.chesstier.platform.currentTimeMillis
import app.chesstier.resources.*
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.NightColors
import app.chesstier.ui.FullScreenFrame
import app.chesstier.ui.PaperButton
import app.chesstier.ui.academy.RecordResume
import app.chesstier.ui.academy.ResumeTarget
import app.chesstier.journey.EloChange
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.stringResource

private const val FICHAS_PATH = "files/academy/openings/fichas.json"
private const val DAY_MS = 86_400_000L

/** The ficha book, read once off the main thread; null while loading or if the file is unreadable. */
@OptIn(ExperimentalResourceApi::class)
@Composable
private fun rememberFichaBook(area: OpeningsArea? = null): FichaBook? {
    var book by remember { mutableStateOf<FichaBook?>(null) }
    LaunchedEffect(Unit) {
        book = withContext(Dispatchers.Default) { FichaBookReader.parse(Res.readBytes(FICHAS_PATH).decodeToString()) }
            ?.also { area?.useCatalog(it) }
    }
    return book
}

/** Reads the ficha catalog for the hub card total; true once [area] knows it (recomposes the hub). */
@Composable
fun rememberOpeningsCatalogLoaded(area: OpeningsArea): Boolean = rememberFichaBook(area) != null

@Composable
private fun Loading(onBack: () -> Unit, message: Int) = FullScreenFrame(onBack) {
    Text(
        stringResource(if (message == 0) Res.string.academy_openings_loading else Res.string.academy_openings_not_found),
        Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge.copy(color = ChessTier.colors.support),
    )
}

@Composable
fun OpeningsListRoute(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val book = rememberFichaBook() ?: return Loading(onBack, 0)
    val notation = app.chesstier.ui.academy.LocalNotationProgress.current
    var inCourse by remember { mutableStateOf(false) }
    var exercise by remember { mutableStateOf<app.chesstier.academy.notation.NotationExercise?>(null) }
    var refresh by remember { mutableStateOf(0) }
    FullScreenFrame(onBack = { if (exercise != null) exercise = null else if (inCourse) inCourse = false else onBack() }) {
        val open = exercise
        when {
            notation != null && open != null -> app.chesstier.academy.notation.NotationExerciseScreen(open, onSolved = { notation.markDone(open.id); refresh++; exercise = null })
            notation != null && inCourse -> { refresh.let { }; app.chesstier.academy.notation.NotationCourseScreen(notation, onOpen = { exercise = it }) }
            else -> OpeningsListContent(
                book, onOpen = { onOpen(it.id) },
                notation = notation?.let { NotationCard(it.doneCount(), app.chesstier.academy.notation.NotationCourse.exercises.size) { inCourse = true } },
            )
        }
    }
}

@Composable
fun FichaRoute(id: String, reviews: ReviewBook, resume: ResumeTarget, onBack: () -> Unit, onTrain: () -> Unit, onPlayHere: (fen: String) -> Unit) {
    val book = rememberFichaBook() ?: return Loading(onBack, 0)
    val ficha = book.fichas.firstOrNull { it.id == id }
    val replay = ficha?.let { PlayFromHere.replay(it) } ?: return Loading(onBack, 1)
    val due = remember(id) { id in reviews.due(currentTimeMillis() / DAY_MS) }
    RecordResume(resume, ficha.id, ficha.name, stringResource(Res.string.academy_resume_openings_ficha))
    FullScreenFrame(onBack) { FichaContent(ficha, replay, onTrain, onPlayHere, dueToday = due) }
}

@Composable
fun TrainRoute(id: String, reviews: ReviewBook, resume: ResumeTarget, onBack: () -> Unit, onFinished: suspend () -> EloChange? = { null }) {
    val book = rememberFichaBook() ?: return Loading(onBack, 0)
    val ficha = book.fichas.firstOrNull { it.id == id }
    if (ficha == null || LineTrainer.of(ficha, ficha.side) == null) return Loading(onBack, 1)
    RecordResume(resume, ficha.id, ficha.name, stringResource(Res.string.academy_resume_openings_train))
    FullScreenFrame(onBack) { TrainContent(ficha, reviews, onBack, onFinished) }
}

@Composable
private fun TrainContent(ficha: Ficha, reviews: ReviewBook, onBack: () -> Unit, onFinished: suspend () -> EloChange?) {
    var round by remember { mutableStateOf(0) }
    key(round) {
        val drill = remember { checkNotNull(LineDrill.of(ficha)) { "checked by TrainRoute" } }
        // LineDrill is plain mutable state: this counter makes the screen read it again after each move.
        var tick by remember { mutableStateOf(0) }
        var wrong by remember { mutableStateOf<DrillStep.Wrong?>(null) }
        var days by remember { mutableStateOf<Int?>(null) }
        var eloChange by remember { mutableStateOf<EloChange?>(null) }
        // The answered card stays on the table (green, or red with the right move) before the next one comes in.
        var feedback by remember { mutableStateOf<CardFace?>(null) }
        var serial by remember { mutableStateOf(0) }
        val scope = rememberCoroutineScope()
        val color = if (ficha.side == FichaSide.WHITE) PlayerColor.WHITE else PlayerColor.BLACK
        LaunchedEffect(Unit) { drill.start(); tick++ }
        check(tick >= 0) // reads the counter so the composition observes it
        val done = drill.stage == DrillStage.DONE
        val cards = drill.stage == DrillStage.CARDS || drill.stage == DrillStage.RANDOM_CARDS || (done && feedback != null)
        fun nextCard() { feedback = null; wrong = null; serial++ }
        LaunchedEffect(feedback?.status, feedback?.serial) {
            if (feedback?.status == CardStatus.GREEN) { delay(GREEN_HOLD_MS); nextCard() }
        }
        fun finish() {
            if (!drill.claimCompletion()) return // Elo and review count once per conclusion
            val state = reviews.record(ficha.id, if (drill.unaidedErrors == 0) Grade.PASS else Grade.FAIL, currentTimeMillis() / DAY_MS)
            days = state.intervalDays
            scope.launch { eloChange = onFinished() }
        }
        val interaction = BoardInteraction(
            canPick = { sq -> !done && feedback?.status != CardStatus.RED && feedback?.status != CardStatus.GREEN &&
                ChessGame.fromFen(drill.fen).pieceAt(sq)?.isUpperCase() == (color == PlayerColor.WHITE) },
            targetsFrom = { from -> ChessGame.fromFen(drill.fen).legalMoves().filter { it.from == from }.map { it.to }.toSet() },
            onMove = { from, to ->
                val inCards = drill.stage == DrillStage.CARDS || drill.stage == DrillStage.RANDOM_CARDS
                val before = drill.fen
                val line = drill.lineMove
                when (val step = drill.play(Move(from, to))) {
                    is DrillStep.Wrong -> {
                        wrong = step
                        if (inCards) feedback = CardFace(serial, before, CardStatus.RED, line?.let { it.from to it.to })
                    }
                    DrillStep.Right -> {
                        wrong = null
                        if (inCards) feedback = CardFace(serial, before, CardStatus.GREEN)
                    }
                }
                tick++
                if (drill.stage == DrillStage.DONE) finish()
            },
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(Res.string.academy_openings_train_title), style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support))
            Text(ficha.name, style = MaterialTheme.typography.headlineMedium)
            if (done && feedback == null) {
                val review = if (drill.unaidedErrors == 0) stringResource(Res.string.academy_openings_train_clean, days ?: 1)
                else stringResource(Res.string.academy_openings_train_errors, drill.unaidedErrors)
                DrillCelebration(eloChange, review, onAgain = { round++ }, onBack = onBack)
            } else if (cards) {
                Text(stageLabel(drill), style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support))
                val face = feedback ?: CardFace(serial, drill.fen, CardStatus.PENDING)
                val w = wrong
                val message = when {
                    face.status == CardStatus.GREEN -> stringResource(Res.string.academy_openings_card_green)
                    face.status == CardStatus.RED && w != null -> stringResource(Res.string.academy_openings_train_card_red, PortugueseNotation.fromSan(w.expectedSan))
                    else -> stringResource(Res.string.academy_openings_train_turn)
                }
                FlashcardPile(face, color, drill.cardsLeft, message, interaction) {
                    if (face.status == CardStatus.RED) PaperButton(stringResource(Res.string.academy_openings_card_next), onClick = ::nextCard, primary = true, modifier = Modifier.fillMaxWidth())
                }
            } else {
                ChessBoardView(
                    placement = drill.fen.substringBefore(' '), userColor = color, orientation = BoardOrientation.Normal, highlight = null,
                    hintArrow = drill.hintArrow,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f), interaction = interaction,
                )
                Column(
                    Modifier.fillMaxWidth().background(ChessTier.colors.bubble, RoundedCornerShape(20.dp))
                        .border(1.dp, ChessTier.colors.line, RoundedCornerShape(20.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stageLabel(drill), style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support))
                    val w = wrong
                    val message = if (w != null) stringResource(Res.string.academy_openings_train_wrong, PortugueseNotation.fromSan(w.expectedSan), ficha.why)
                    else stringResource(Res.string.academy_openings_train_turn)
                    Text(message, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private const val GREEN_HOLD_MS = 600L

/** Card-frame feedback colors of the drill; [night] picks the variant that keeps 3:1 against the card. */
internal object DrillFrame {
    fun green(night: Boolean): Color = if (night) Color(0xFF3FA06A) else Color(0xFF2E7D4F)
    fun red(night: Boolean): Color = if (night) Color(0xFFE0675A) else Color(0xFFB3382C)
}

@Composable
private fun stageLabel(drill: LineDrill): String = when (drill.stage) {
    DrillStage.GUIDED -> stringResource(Res.string.academy_openings_stage_guided)
    DrillStage.ARROWS -> stringResource(Res.string.academy_openings_stage_arrows)
    DrillStage.LINEAR -> stringResource(Res.string.academy_openings_stage_linear, drill.linearRunsLeft)
    DrillStage.CARDS -> stringResource(Res.string.academy_openings_stage_cards, drill.cardsGreen, drill.cardsTotal)
    DrillStage.RANDOM_CARDS -> stringResource(Res.string.academy_openings_stage_random, drill.cardsGreen, drill.cardsTotal)
    DrillStage.DONE -> stringResource(Res.string.academy_openings_stage_done)
}

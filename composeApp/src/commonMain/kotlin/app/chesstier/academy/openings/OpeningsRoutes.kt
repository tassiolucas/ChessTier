package app.chesstier.academy.openings

import androidx.compose.runtime.saveable.rememberSaveable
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
import app.chesstier.ui.kit.DsButton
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
    var inCourse by rememberSaveable { mutableStateOf(false) }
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
    val canTrain = app.chesstier.academy.training.rememberHasTrainingPack("openings", id)
    RecordResume(resume, ficha.id, ficha.name, stringResource(Res.string.academy_resume_openings_ficha))
    FullScreenFrame(onBack) { FichaContent(ficha, replay, onTrain, onPlayHere, dueToday = due, canTrain = canTrain, autoplay = true) }
}

@Composable
fun TrainRoute(
    id: String, reviews: ReviewBook, resume: ResumeTarget, onBack: () -> Unit, onFinished: suspend () -> EloChange? = { null },
    onMistake: (fen: String, expectedUci: String, openingName: String) -> Unit = { _, _, _ -> },
    lineId: String? = null,
) {
    val book = rememberFichaBook() ?: return Loading(onBack, 0)
    val ficha = book.fichas.firstOrNull { it.id == id } ?: return Loading(onBack, 1)
    RecordResume(resume, ficha.id, ficha.name, stringResource(Res.string.academy_resume_openings_train))
    app.chesstier.academy.training.TrainingRoute(MASTERY_TRACK, app.chesstier.academy.training.TrainingSubject.of(ficha), reviews, onBack, onFinished,
        onMistake = { fen, uci -> onMistake(fen, uci, ficha.name) }, lineId = lineId)
}

package app.chesstier.academy.training

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import app.chesstier.academy.openings.Ficha
import app.chesstier.academy.openings.Grade
import app.chesstier.academy.openings.ReviewBook
import app.chesstier.journey.EloChange
import app.chesstier.platform.currentTimeMillis
import app.chesstier.resources.*
import app.chesstier.academy.mastery.MasteryUpdate
import app.chesstier.assets.EmbeddedTrainingPacks
import app.chesstier.assets.TrainingPackLibrary
import app.chesstier.training.learn.Chapter
import app.chesstier.training.learn.ChapterMastery
import app.chesstier.training.learn.Chapters
import app.chesstier.training.learn.Medal
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.TrainingPack
import androidx.compose.runtime.collectAsState
import app.chesstier.training.pack.TrainingPackCheck
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingHeading
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingStage
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.stringResource

private const val DAY_MS = 86_400_000L

/** The packs bundled with the app (offline), read from the resources; null when there is none for [track]/[id]. */
@OptIn(ExperimentalResourceApi::class)
val BundledTrainingPacks = EmbeddedTrainingPacks { track, id ->
    withContext(Dispatchers.Default) { runCatching { Res.readBytes("files/training/$track/$id.json").decodeToString() }.getOrNull() }
}

/** Where the training screens get their packs; App provides the facade's (R2 + cache), previews and tests get the bundled ones only. */
val LocalTrainingPacks = staticCompositionLocalOf { TrainingPackLibrary(null, BundledTrainingPacks) }

/** True once the library finds a trainable pack for [id]; false while loading or when there is none. */
@Composable
fun rememberHasTrainingPack(track: String, id: String): Boolean {
    val packs = LocalTrainingPacks.current
    var has by remember(id, packs) { mutableStateOf(false) }
    LaunchedEffect(id, packs) { has = withContext(Dispatchers.Default) { packs.pack(track, id) } != null }
    return has
}

/** What the training needs to know about the thing being trained, whether a ficha of the openings or a theme of the middlegame/endgames. */
class TrainingSubject(
    val id: String, val title: String?, val subtitle: String?, val levels: String?, val groupLabel: String? = null,
) {
    companion object {
        fun of(ficha: Ficha) = TrainingSubject(
            ficha.id, ficha.name, TrainingHeading.moves(ficha.pgn),
            TrainingHeading.levels(ficha.levelMin, ficha.levelMax),
        )
    }
}

/** Reviews and Elo of the themes, provided by App (null only in isolated previews, where the training is not offered). */
class ThemeTrainingEnv(val reviews: ReviewBook, val onFinished: suspend () -> EloChange?, val onLessonDone: suspend () -> EloChange? = { null })
val LocalThemeTraining = staticCompositionLocalOf<ThemeTrainingEnv?> { null }

/**
 * Training of one line of the Academy (#456): intro, guided, alone, the hard ones, the pile and the end, over [TrainingSession].
 * No bottom bar. The decisions live in [TrainingFlow]; this only wires the screen to it and credits the Elo and the review once.
 */
@Composable
fun TrainingRoute(
    track: String, subject: TrainingSubject, reviews: ReviewBook, onBack: () -> Unit, onFinished: suspend () -> EloChange?,
    /** The student played a wrong move: the position and the line's move (UCI), for the mistake log (#569). */
    onMistake: (fen: String, expectedUci: String) -> Unit = { _, _ -> },
    /** A variant or trap of the pack to train instead of its main line (#467); trained whole, with no chapters, stars or review of the ficha. */
    lineId: String? = null,
) {
    var round by rememberSaveable { mutableStateOf(0) }
    var pack by remember(round) { mutableStateOf<TrainingPack?>(null) }
    var missing by remember(round) { mutableStateOf(false) }
    val packs = LocalTrainingPacks.current
    LaunchedEffect(round) {
        val loaded = withContext(Dispatchers.Default) { packs.pack(track, subject.id) }
        pack = loaded
        missing = loaded == null
    }
    val loaded = pack
    when {
        missing -> Box(Modifier.fillMaxSize().padding(24.dp)) {
            Text(stringResource(Res.string.academy_training_not_found), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
        }
        loaded != null -> {
            // A configuration change (font scale, theme, language, density) recreates the screen: the flow is saved as its action log and replayed (#609).
            val learning = LocalAcademyLearning.current ?: remember { AcademyLearning.local() }
            val line = remember(loaded, lineId) { loaded.trainableLine(lineId) }
            val total = remember(loaded, line) { TrainingSession.of(loaded, line)?.moveCount }
            // Openings are split into chapters of 4 to 6 moves (AC-ACA-23); a line that fits in one trains as a whole.
            val chapters = remember(loaded, total, line) { if (line == null && loaded.phase == PackPhase.OPENING && total != null) Chapters.of(total).takeIf { it.size > 1 }.orEmpty() else emptyList() }
            var chapterNumber by rememberSaveable(loaded) { mutableStateOf(1) }
            val chapter = chapters.firstOrNull { it.number == chapterNumber }
            val playable = remember(loaded, chapter, line) { TrainingSession.of(loaded, line, chapter = chapter) != null }
            if (!playable) Box(Modifier.fillMaxSize().padding(24.dp)) {
                Text(stringResource(Res.string.academy_training_not_found), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
            } else {
                val onQuiz = { right: Boolean -> if (right) learning.onPlanQuizRight() }
                val flow = rememberSaveable(loaded, chapter, line, saver = trainingFlowSaver(loaded, chapter, onQuiz, line, onMistake)) { checkNotNull(newFlow(loaded, onMistake, chapter, onQuiz, line)) }
                val book by learning.chapters.book.collectAsState()
                val rows = chapters.map { ChapterRow(it.number, it.from, it.count, book.of(subject.id, it.number)) }
                // A variant says which one it is in the heading, with its own first moves (a trap parts from the main line early).
                val shown = loaded.lines.firstOrNull { it.id == line }?.let { l ->
                    TrainingSubject(subject.id, "${subject.title ?: loaded.title}: ${l.name}", TrainingHeading.line(l), subject.levels, subject.groupLabel)
                } ?: subject
                TrainingContent(
                    flow, shown, reviews, onBack, onFinished, onTrainAgain = { round++ },
                    chapters = rows, chapter = chapter?.number ?: 1, medal = if (rows.isEmpty()) null else ChapterMastery.of(rows.map { it.stars }),
                    onPickChapter = { chapterNumber = it },
                    onChapterFinished = { stars -> chapter?.let { learning.onChapterFinished(subject.id, it.number, stars) } },
                    recordReview = line == null,
                    // chapters keep their own stars and medal (AC-ACA-23, 24); a variant trained from the history records neither (#467)
                    track = track.takeIf { chapter == null && line == null },
                )
            }
        }
    }
}

private val EloChangeSaver: Saver<EloChange?, Any> = Saver(
    save = { it?.let { c -> listOf(c.before, c.after, c.reachedCeiling) } ?: "none" },
    restore = { v -> (v as? List<*>)?.let { EloChange(it[0] as Int, it[1] as Int, it[2] as Boolean) } },
)

private fun newFlow(pack: TrainingPack, onMistake: (fen: String, expectedUci: String) -> Unit, chapter: Chapter? = null, onQuiz: (Boolean) -> Unit = {}, lineId: String? = null): TrainingFlow? =
    TrainingSession.of(pack, lineId, chapter = chapter)?.let { TrainingFlow(pack, it, onMistake, onQuiz) }

/** Saves a [TrainingFlow] as its action log ([TrainingFlow.saved]) and rebuilds it by replaying it on a fresh flow of [pack]. */
internal fun trainingFlowSaver(
    pack: TrainingPack, chapter: Chapter? = null, onQuiz: (Boolean) -> Unit = {}, lineId: String? = null, onMistake: (fen: String, expectedUci: String) -> Unit,
): Saver<TrainingFlow, String> =
    Saver(save = { it.saved }, restore = { log -> newFlow(pack, onMistake, chapter, onQuiz, lineId)?.also { it.restore(log) } })

@Composable
internal fun TrainingContent(
    flow: TrainingFlow, subject: TrainingSubject, reviews: ReviewBook, onBack: () -> Unit, onFinished: suspend () -> EloChange?, onTrainAgain: () -> Unit,
    chapters: List<ChapterRow> = emptyList(), chapter: Int = 1, medal: Medal? = null, onPickChapter: (Int) -> Unit = {}, onChapterFinished: (stars: Int) -> Unit = {},
    /** False for a variant trained from the history (#467): the review schedule belongs to the ficha's main line. */
    recordReview: Boolean = true,
    /** Track of the pack ("openings", "middlegame", "endgames"), the key of its stars and medal; null where nothing is recorded (AC-ACA-26). */
    track: String? = null,
) {
    // The session is plain mutable state: this counter makes the screen read the flow again after each action.
    var tick by remember { mutableStateOf(0) }
    // Kept across a configuration change: the completion is claimed once, so the "ELO GANHO" card cannot be rebuilt (#609).
    var eloChange by rememberSaveable(stateSaver = EloChangeSaver) { mutableStateOf<EloChange?>(null) }
    var reviewDays by rememberSaveable { mutableStateOf<Int?>(null) }
    // Not saveable on purpose: after a configuration change the end screen keeps the Elo and the review; the stars stay in the book.
    var reward by remember { mutableStateOf<MasteryUpdate?>(null) }
    val mastery = LocalAcademyMastery.current
    val scope = rememberCoroutineScope()
    val view = remember(tick) { flow.view() }
    fun act(block: () -> Unit) { block(); tick++ }

    LaunchedEffect(view is TrainingView.Done) {
        if (view is TrainingView.Done && flow.claimCompletion()) { // Elo and review count once per conclusion
            val grade = if (flow.unaidedErrors == 0) Grade.PASS else Grade.FAIL
            if (recordReview) reviewDays = reviews.record(subject.id, grade, currentTimeMillis() / DAY_MS).intervalDays
            onChapterFinished(flow.stars)
            if (track != null) reward = mastery?.record?.invoke(track, subject.id, flow.result) // stars, medal and XP, once (AC-ACA-26)
            scope.launch { eloChange = onFinished() }
        }
    }
    val interaction = trainingInteraction(flow) { act(it) }
    val ctx = trainingContext(subject, flow, eloChange, reviewDays).copy(
        chapters = chapters, chapter = chapter, medal = medal, chapterStars = flow.stars, reward = reward,
    )
    val actions = TrainingActions(
        onBack = onBack, onStart = { act(flow::start) }, onTryAgain = { act(flow::tryAgain) }, onSeeMove = { act(flow::askForHelp) },
        onHint = { act(flow::showHint) }, onHelp = { act(flow::askForHelp) },
        onContinue = onBack, onTrainAgain = onTrainAgain, onSettled = { act(flow::settled) }, holdMistake = flow.mistakeHeld,
        onQuiz = { act { flow.answerQuiz(it) } }, onPickChapter = onPickChapter,
    )
    TrainingScreen(view, ctx, interaction.takeIf { flow.acceptsMoves }, actions)
}

/** The board's hands for [flow]: the move goes with no piece, so a promotion becomes a queen inside [TrainingFlow.play] (#557). [act] runs it and redraws. */
internal fun trainingInteraction(flow: TrainingFlow, act: (() -> Unit) -> Unit) = BoardInteraction(
    canPick = { flow.canPick(it) },
    targetsFrom = { flow.targets(it) },
    onMove = { from, to -> act { flow.play(from, to) } },
)

/** The "Treinar posições" / "Treinar o final" button of a theme page; it only appears once the theme has a pack to train. */
@Composable
fun TrainThemeButton(endgame: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    TrainingButton(
        stringResource(if (endgame) Res.string.academy_training_start_endgame else Res.string.academy_training_start_middlegame),
        onClick, modifier, primary = true,
    )

/** The screen's context. The side comes from the pack through [flow], never from the caller's [subject] (#486). */
internal fun trainingContext(subject: TrainingSubject, flow: TrainingFlow, eloChange: EloChange?, reviewDays: Int?) = TrainingContext(
    title = subject.title ?: flow.title, subtitle = subject.subtitle ?: flow.subtitle, white = flow.studentWhite,
    levels = subject.levels, eloBefore = eloChange?.before, eloAfter = eloChange?.after, reviewDays = reviewDays,
    kind = flow.phase, groupLabel = subject.groupLabel, combo = flow.combo,
)

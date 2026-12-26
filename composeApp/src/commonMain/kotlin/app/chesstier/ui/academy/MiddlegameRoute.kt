package app.chesstier.ui.academy

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import app.chesstier.academy.middlegame.MiddlegameCatalog
import app.chesstier.academy.middlegame.MiddlegameProgressStore
import app.chesstier.academy.middlegame.MiddlegameScreen
import app.chesstier.academy.middlegame.MiddlegameLessonScreen
import app.chesstier.academy.middlegame.MiddlegameTexts
import app.chesstier.academy.training.LocalThemeTraining
import app.chesstier.academy.training.TrainingRoute
import app.chesstier.academy.training.TrainingSubject
import app.chesstier.academy.training.rememberHasTrainingPack
import app.chesstier.training.session.TrainingHeading
import app.chesstier.training.session.TrainingThemes
import app.chesstier.training.session.TrainingTrack
import app.chesstier.resources.Res
import app.chesstier.resources.academy_resume_middlegame
import app.chesstier.ui.FullScreenFrame
import app.chesstier.ui.PlatformBackHandler
import org.jetbrains.compose.resources.stringResource

/** Progress of the notation course, provided by App (null only in isolated previews). */
val LocalNotationProgress = staticCompositionLocalOf<app.chesstier.academy.notation.NotationProgressStore?> { null }

/** Progress store of the Meio de jogo area, provided by App (null only in isolated previews). */
val LocalMiddlegameProgress = staticCompositionLocalOf<MiddlegameProgressStore?> { null }

/**
 * Entry of the Meio de jogo area: the four sections (6g); a section opens its first lesson not finished yet
 * (or the first one), and finishing a lesson goes back to the sections. [itemId] reopens a lesson.
 */
@Composable
fun MiddlegameRoute(itemId: String?, onBack: () -> Unit, direct: Boolean = false) {
    val progress = LocalMiddlegameProgress.current ?: return
    var lessonId by rememberSaveable { mutableStateOf(itemId?.takeIf { id -> MiddlegameCatalog.lessons.any { it.id == id } }) }
    var refresh by remember { mutableIntStateOf(0) }
    // Opened from the Treino livre: Back leaves to it in one step; once the player goes to the area's list, the list rules again.
    var byLink by rememberSaveable { mutableStateOf(direct && lessonId != null) }
    val lesson = MiddlegameCatalog.lessons.firstOrNull { it.id == lessonId }
    val lessonTitle = lesson?.let { MiddlegameTexts.of(it.id) }?.let { stringResource(it.title) }.orEmpty()
    RecordResume(LocalMiddlegameResume.current, lesson?.id, lessonTitle, stringResource(Res.string.academy_resume_middlegame))
    val env = LocalThemeTraining.current
    val packId = lesson?.let { TrainingThemes.packFor(TrainingTrack.MIDDLEGAME, it.id) }
    val canTrain = env != null && packId != null && rememberHasTrainingPack("middlegame", packId)
    var training by rememberSaveable(lessonId) { mutableStateOf(false) }
    var completedId by rememberSaveable { mutableStateOf<String?>(null) }
    // Elo of the lesson just finished (first time only), like the puzzle lessons (#531).
    var completedElo by remember { mutableStateOf<app.chesstier.journey.EloChange?>(null) }
    // AC-ACA-17 / #735: the system Back takes the same step as the screen's arrow (training/lesson -> list -> Academia).
    val stepBack: () -> Unit = {
        if (training) training = false
        else if (completedId != null) { completedId = null; completedElo = null; lessonId = null; byLink = false }
        else if (lessonId != null && byLink) onBack()
        else if (lessonId != null) lessonId = null
        else onBack()
    }
    PlatformBackHandler(enabled = training || completedId != null || lessonId != null, onBack = stepBack)
    if (training && lesson != null && packId != null && env != null) {
        val subject = TrainingSubject(packId, null, null, TrainingHeading.levels(lesson.section.levelFrom, lesson.section.levelTo))
        TrainingRoute("middlegame", subject, env.reviews, onBack = { training = false }, onFinished = env.onFinished)
        return
    }
    val scope = rememberCoroutineScope()
    val completed = completedId?.let { id -> MiddlegameCatalog.lessons.firstOrNull { it.id == id } }
    FullScreenFrame(onBack = stepBack) {
        if (completed != null) {
            val texts = MiddlegameTexts.of(completed.id)
            app.chesstier.ui.lessons.LessonCompleteScreen(
                lessonName = texts?.let { stringResource(it.title) }.orEmpty(),
                elo = completedElo,
                footer = null,
                summary = texts?.let { stringResource(it.explanation) },
                onContinue = { completedId = null; completedElo = null; lessonId = null; byLink = false },
            )
        } else if (lesson != null) {
            MiddlegameLessonScreen(
                lesson,
                onFinished = {
                    val first = !progress.isDone(lesson.id)
                    progress.markDone(lesson.id); refresh++; completedElo = null; completedId = lesson.id
                    if (first && env != null) scope.launch { completedElo = env.onLessonDone() }
                },
                onTrain = { training = true }.takeIf { canTrain },
            )
        } else {
            refresh.let { }
            MiddlegameScreen(progress, onOpenSection = { section ->
                val inSection = MiddlegameCatalog.bySection(section)
                lessonId = (inSection.firstOrNull { !progress.isDone(it.id) } ?: inSection.firstOrNull())?.id
            })
        }
    }
}

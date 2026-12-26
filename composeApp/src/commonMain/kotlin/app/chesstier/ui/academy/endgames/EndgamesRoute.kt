package app.chesstier.ui.academy.endgames

import app.chesstier.resources.*
import app.chesstier.academy.TutorBands
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.chesstier.academy.AcademyResume
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.endgames.EndgameCatalog
import app.chesstier.ui.FullScreenFrame
import app.chesstier.academy.training.LocalThemeTraining
import app.chesstier.academy.training.TrainingRoute
import app.chesstier.academy.training.TrainingSubject
import app.chesstier.academy.training.rememberHasTrainingPack
import app.chesstier.training.session.TrainingHeading
import app.chesstier.training.session.TrainingThemes
import app.chesstier.training.session.TrainingTrack
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.getString

/**
 * Entry of the Finais area (registered in `academyAreaScreens`). [itemId] reopens a lesson ("Continuar").
 * The "play" card opens the first lesson not completed yet.
 */
@Composable
fun EndgamesRoute(itemId: String?, onBack: () -> Unit, direct: Boolean = false) {
    val env = LocalEndgamesEnvironment.current ?: remember { EndgamesEnvironment.isolated() }
    var lessonId by rememberSaveable { mutableStateOf(itemId?.takeIf { EndgameCatalog.byId(it) != null }) }
    var progress by remember { mutableIntStateOf(0) }
    // Opened from the Treino livre: Back leaves to it in one step; once the player goes to the area's list, the list rules again.
    var byLink by rememberSaveable { mutableStateOf(direct && lessonId != null) }
    val lesson = lessonId?.let(EndgameCatalog::byId)

    // Opening Finais fetches the tablebase pack (sha256-checked, resumable, Wi-Fi only if the user chose so).
    LaunchedEffect(env) { env.prepare() }

    LaunchedEffect(lessonId) {
        val opened = lessonId?.let(EndgameCatalog::byId) ?: return@LaunchedEffect
        val span = TutorBands.eloSpan(opened.level.number..opened.level.number).let { getString(Res.string.academy_openings_band, it.min, it.max) }
        env.academyStore?.record(AcademyResume(AcademyAreaId.ENDGAMES.key, opened.id, getString(lessonTitle.getValue(opened.id)), getString(Res.string.academy_endgames_resume_tag, span)))
    }

    val themes = LocalThemeTraining.current
    val packId = lesson?.let { TrainingThemes.packFor(TrainingTrack.ENDGAMES, it.id) }
    val canTrain = themes != null && packId != null && rememberHasTrainingPack("endgames", packId)
    var training by rememberSaveable(lessonId) { mutableStateOf(false) }
    // AC-ACA-17 / #735: the system Back takes the same step as the screen's arrow (training/lesson -> list -> Academia).
    val stepBack: () -> Unit = { if (training) training = false else if (lessonId != null && byLink) onBack() else if (lessonId != null) lessonId = null else onBack() }
    app.chesstier.ui.PlatformBackHandler(enabled = training || lessonId != null, onBack = stepBack)
    if (training && lesson != null && packId != null && themes != null) {
        val subject = TrainingSubject(packId, null, null, TrainingHeading.levels(lesson.level.number, lesson.level.number), stringResource(groupTitle(lesson.group)))
        TrainingRoute(ENDGAMES_TRACK, subject, themes.reviews, onBack = { training = false }, onFinished = themes.onFinished)
        return
    }
    FullScreenFrame(onBack = stepBack) {
        if (lesson != null) {
            EndgameLessonScreen(lesson, env, onCompleted = { env.area.markDone(lesson.id); progress++ }, onTrain = { training = true }.takeIf { canTrain })
        } else {
            EndgamesScreen(
                done = env.area.done().also { progress.let { } },
                onOpen = { lessonId = it.id },
                onPlay = { lessonId = (EndgameCatalog.lessons.firstOrNull { it.id !in env.area.done() } ?: EndgameCatalog.lessons.first()).id },
            )
        }
    }
}

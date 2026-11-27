package app.chesstier.ui.lessons

import app.chesstier.coach.reaction.Expression
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.chesstier.TrainingFacade
import app.chesstier.lessons.LessonLines
import app.chesstier.lessons.TutorLessons
import app.chesstier.match.MatchPose
import app.chesstier.resources.Res
import app.chesstier.speech.SpeechCue
import app.chesstier.ui.ChessTier
import app.chesstier.ui.kit.SpeechBubble
import app.chesstier.ui.kit.TypingSpeechBubble
import app.chesstier.ui.match.CoachRow
import app.chesstier.ui.phraseBankPath
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * A voz da tutora nas lições (#612): [speak] manda a fala para a mesma fila de voz do coach; [cue] é a fala gravada
 * que toca agora, que o balão segue palavra a palavra. Ausente (testes de tela), a lição mostra o balão sem voz.
 */
class LessonVoice(val speak: (String, Boolean) -> Unit, val cue: SpeechCue?, val showAllAtOnce: Boolean, val shown: String? = null, val preload: (List<String>) -> Unit = {}, val cut: () -> Unit = {})

val LocalLessonVoice = compositionLocalOf<LessonVoice?> { null }

/** true nas cópias que só servem para medir o layout (#519): o balão delas aparece estático e nunca fala. */
val LocalMeasureOnly = compositionLocalOf { false }

/** As falas das lições da Sarah (#623); vazio até o catálogo carregar ou em teste de tela. */
val LocalLessonLines = compositionLocalOf { LessonLines.EMPTY }

/** Carrega a seção `licoes` do catálogo da Sarah (fora da Main não é preciso: o arquivo é pequeno); [LessonLines.EMPTY] até chegar ou se falhar. */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun rememberSarahLessonLines(): LessonLines {
    var lines by remember { mutableStateOf(LessonLines.EMPTY) }
    LaunchedEffect(Unit) {
        lines = runCatching { LessonLines.parse(Res.readBytes(phraseBankPath(TutorLessons.SARAH.tutorId)).decodeToString()) }.getOrDefault(LessonLines.EMPTY)
    }
    return lines
}

/**
 * Liga a voz da tutora às telas de [content] (lição, revisão, conclusão): fila de voz do coach, balão sincronizado e as
 * falas do catálogo. Sair corta a fala que ainda toca.
 */
@Composable
fun ProvideLessonVoice(facade: TrainingFacade, content: @Composable () -> Unit) {
    val cue by facade.speechCue.collectAsState()
    val showAllAtOnce = facade.profile.collectAsState().value.showFullTextAtOnce
    val shown by facade.lessonShown.collectAsState()
    val voice = remember(cue, showAllAtOnce, shown) { LessonVoice({ text, aloud -> facade.speakLesson(text, aloud) }, cue, showAllAtOnce, shown, facade::preloadLessonSpeech, facade::cutSpeech) }
    val lines = rememberSarahLessonLines()
    DisposableEffect(Unit) { onDispose { facade.stopLessonSpeech() } }
    CompositionLocalProvider(LocalLessonVoice provides voice, LocalLessonLines provides lines, content = content)
}

/**
 * O balão de uma fala de lição. Com [LocalLessonVoice] e [speak], a fala toca pela fila de voz e o balão segue o áudio
 * ([replay] muda para repetir a mesma fala, ex.: segundo erro); sem voz (testes de tela), balão estático.
 */
@Composable
fun LessonSpeechBubble(text: String, speak: Boolean = true, replay: Any? = null) {
    val voice = LocalLessonVoice.current
    if (text.isBlank()) return
    if (voice == null || LocalMeasureOnly.current) {
        SpeechBubble(text, hasMore = false)
    } else {
        // Todo balão da Sarah passa pela fila: com voz, ou como texto ("sem áudio") quando [speak] é false (#650).
        // Girar a tela recria a composição: quem já falou esta fala (e este replay) não fala de novo (#639).
        val spoken = rememberSaveable { mutableStateOf<String?>(null) }
        val mounted = remember { booleanArrayOf(false) }
        LaunchedEffect(text, replay, speak) {
            if (LessonSpeechOnce.shouldSpeak(spoken.value, text, replay)) {
                // A fala de quando a tela abre é de evento e entra atrás do que toca; trocar o texto depois é ação da pessoa (avançar, responder) e corta (#674).
                if (mounted[0]) voice.cut()
                mounted[0] = true
                spoken.value = LessonSpeechOnce.mark(text, replay)
                voice.speak(text, speak)
            }
        }
        // O balão só aparece com o áudio dele pronto (ou sem voz): espera curta, nunca o texto de uma fala e o áudio de outra (#650).
        if (voice.shown == text) {
            TypingSpeechBubble(listOf(text), cue = voice.cue.takeIf { speak }, showAllAtOnce = voice.showAllAtOnce)
        }
    }
}

/**
 * A Sarah numa tela de lição: retrato com a expressão [mood] (#622) e o [LessonSpeechBubble]. [speak] false = o balão mostra o texto sem
 * tocar nada (estado da tela, dica); fala vazia = só o retrato.
 */
@Composable
fun SarahSays(
    text: String,
    modifier: Modifier = Modifier,
    mood: Expression = Expression.NEUTRAL,
    speak: Boolean = true,
    replay: Any? = null,
    detail: String? = null,
) = CoachRow(
    TutorLessons.SARAH.tutorName, MatchPose.Idle, modifier, expression = mood,
    underBubble = { detail?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support), modifier = Modifier.testTag("coach-detail")) } },
) { LessonSpeechBubble(text, speak, replay) }

/** What the lesson screen shows in Sarah's bubble: the [message] she says (when [aloud]), her [mood] and a silent [detail] under the bubble (square, move, values; #651). */
internal data class Bubble(val message: String, val mood: Expression, val aloud: Boolean, val detail: String? = null)

/** Decide se uma fala de lição toca: a mesma fala e o mesmo [replay] já tocados (guardados pela tela) não repetem ao girar (#639). */
object LessonSpeechOnce {
    fun mark(text: String, replay: Any?): String = "$replay|$text"
    fun shouldSpeak(lastMark: String?, text: String, replay: Any?): Boolean = lastMark != mark(text, replay)
}

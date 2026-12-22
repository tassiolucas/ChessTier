package app.chesstier.ui.lessons

import app.chesstier.coach.reaction.Expression
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

/**
 * O tutor cujas lições estão na tela (#820): rosto, nome e falas do [TutorSays]. O app fornece o tutor do andar atual (AC-AUL-39), então a
 * revisão de erros e o desafio de tema falam com ele; a Sarah só onde nada foi fornecido (testes) e em Primeiros passos, que é dela.
 */
val LocalLessonTutor = compositionLocalOf { TutorLessons.SARAH }

/**
 * false enquanto o catálogo do tutor ainda carrega (#707 o tirou da Main): a tela não mostra o "Sua vez" genérico no lugar da abertura
 * do tutor para trocá-lo depois (AC-VOZ-16, AC-TUT-12). true por padrão: testes de tela injetam as falas já prontas.
 */
val LocalLessonLinesLoaded = compositionLocalOf { true }

/** Carrega a seção `licoes` do catálogo de [tutorId] (o arquivo é pequeno); [LessonLines.EMPTY] até chegar, se falhar ou se o tutor não tem a seção. */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun rememberLessonLines(tutorId: String, loaded: MutableState<Boolean>? = null): LessonLines {
    var lines by remember(tutorId) { mutableStateOf(LessonLines.EMPTY) }
    LaunchedEffect(tutorId) {
        loaded?.value = false
        lines = loadLessonLines(tutorId)
        loaded?.value = true // também quando falha ou o tutor não tem a seção: o fallback só vale depois de a carga acabar
    }
    return lines
}

/**
 * #707: lê e parseia o catálogo (a Sarah tem ~130 KB de JSON) fora da Main; o `LaunchedEffect` da primeira composição roda na Main
 * e o parse a frio (JIT ainda sem aquecer) segurava o primeiro quadro com conteúdo. [dispatcher] e [read] entram para o teste.
 */
@OptIn(ExperimentalResourceApi::class)
internal suspend fun loadLessonLines(
    tutorId: String,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    read: suspend (String) -> ByteArray = { Res.readBytes(it) },
): LessonLines = withContext(dispatcher) {
    runCatching { LessonLines.parse(read(phraseBankPath(tutorId)).decodeToString()) }.getOrDefault(LessonLines.EMPTY)
}

@Composable
fun rememberSarahLessonLines(): LessonLines = rememberLessonLines(TutorLessons.SARAH.tutorId)

/**
 * Liga a voz da tutora às telas de [content] (lição, revisão, conclusão): fila de voz do coach, balão sincronizado e as
 * falas do catálogo. Sair corta a fala que ainda toca.
 */
@Composable
fun ProvideLessonVoice(facade: TrainingFacade, tutor: TutorLessons = LocalLessonTutor.current, content: @Composable () -> Unit) {
    val cue by facade.speechCue.collectAsState()
    val showAllAtOnce = facade.profile.collectAsState().value.showFullTextAtOnce
    val shown by facade.lessonShown.collectAsState()
    val voice = remember(cue, showAllAtOnce, shown, tutor) { LessonVoice({ text, aloud -> facade.speakLesson(text, aloud, tutorId = tutor.tutorId) }, cue, showAllAtOnce, shown, { facade.preloadLessonSpeech(it, tutor.tutorId) }, facade::cutSpeech) }
    val linesLoaded = remember(tutor.tutorId) { mutableStateOf(false) }
    val lines = rememberLessonLines(tutor.tutorId, linesLoaded)
    DisposableEffect(Unit) { onDispose { facade.stopLessonSpeech() } }
    CompositionLocalProvider(LocalLessonVoice provides voice, LocalLessonLines provides lines, LocalLessonLinesLoaded provides linesLoaded.value, LocalLessonTutor provides tutor, content = content)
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
        LaunchedEffect(text, replay, speak) {
            if (LessonSpeechOnce.shouldSpeak(spoken.value, text, replay)) {
                // Trocar o texto do balão não corta: toda fala entra em sequência atrás da que toca (adversário jogou → sua vez, abertura → 1ª instrução).
                // Só a ação da pessoa corta, e quem corta é o handler dela (lance, próxima posição, dica, sair; #674).
                spoken.value = LessonSpeechOnce.mark(text, replay)
                voice.speak(text, speak)
            } else if (voice.shown != text) {
                // #938: recriar a Activity (trocar a fonte) zera o balão (o onDispose do ProvideLessonVoice) e esta fala já foi dita (estado salvo):
                // devolve o balão em texto, sem tocar o áudio de novo.
                voice.speak(text, false)
            }
        }
        // O balão só aparece com o áudio dele pronto (ou sem voz): espera curta, nunca o texto de uma fala e o áudio de outra (#650).
        if (voice.shown == text) {
            TypingSpeechBubble(listOf(text), cue = voice.cue.takeIf { speak }, showAllAtOnce = voice.showAllAtOnce)
        }
    }
}

/**
 * O tutor da lição ([LocalLessonTutor]; a Sarah no andar 1) numa tela de lição: rosto e nome dele, com a expressão [mood] (#622), e o [LessonSpeechBubble]. [speak] false = o balão mostra o texto sem
 * tocar nada (estado da tela, dica); fala vazia = só o retrato.
 */
@Composable
fun TutorSays(
    text: String,
    modifier: Modifier = Modifier,
    mood: Expression = Expression.NEUTRAL,
    speak: Boolean = true,
    replay: Any? = null,
    detail: String? = null,
) = CoachRow(
    LocalLessonTutor.current.tutorName, MatchPose.Idle, modifier, expression = mood,
    underBubble = { detail?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support), modifier = Modifier.testTag("coach-detail")) } },
) { LessonSpeechBubble(text, speak, replay) }

/** What the lesson screen shows in Sarah's bubble: the [message] she says (when [aloud]), her [mood] and a silent [detail] under the bubble (square, move, values; #651). */
internal data class Bubble(val message: String, val mood: Expression, val aloud: Boolean, val detail: String? = null)

/** Decide se uma fala de lição toca: a mesma fala e o mesmo [replay] já tocados (guardados pela tela) não repetem ao girar (#639). */
object LessonSpeechOnce {
    fun mark(text: String, replay: Any?): String = "$replay|$text"
    fun shouldSpeak(lastMark: String?, text: String, replay: Any?): Boolean = lastMark != mark(text, replay)
}

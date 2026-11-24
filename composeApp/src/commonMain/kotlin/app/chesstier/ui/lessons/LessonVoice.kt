package app.chesstier.ui.lessons

import androidx.compose.runtime.compositionLocalOf
import app.chesstier.speech.SpeechCue

/**
 * A voz da tutora nas lições (#612): [speak] manda a fala para a mesma fila de voz do coach; [cue] é a fala gravada
 * que toca agora, que o balão segue palavra a palavra. Ausente (testes de tela), a lição mostra o balão sem voz.
 */
class LessonVoice(val speak: (String) -> Unit, val cue: SpeechCue?, val showAllAtOnce: Boolean)

val LocalLessonVoice = compositionLocalOf<LessonVoice?> { null }

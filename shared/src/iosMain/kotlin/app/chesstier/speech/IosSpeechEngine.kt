package app.chesstier.speech

import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.AVSpeechBoundaryImmediate
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.Foundation.NSThread
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Fala com o `AVSpeechSynthesizer` em pt-BR, preferindo vozes enhanced/premium quando instaladas.
 * A sessão de áudio usa a categoria playback com duckOthers: a música de outros apps abaixa
 * enquanto o coach fala e volta ao normal ao terminar.
 */
@OptIn(ExperimentalForeignApi::class)
class IosSpeechEngine : SpeechEngine {
    private val synthesizer = AVSpeechSynthesizer()
    private val ptVoice: AVSpeechSynthesisVoice? = pickBestVoice()
    private var currentUtterance: AVSpeechUtterance? = null
    private var currentDone: (() -> Unit)? = null

    override val available: Boolean = ptVoice != null

    private val delegate = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) {
            finish(didFinishSpeechUtterance)
        }

        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didCancelSpeechUtterance: AVSpeechUtterance) {
            finish(didCancelSpeechUtterance)
        }
    }

    init {
        synthesizer.delegate = delegate
        if (ptVoice == null) {
            logInfo("Aviso: nenhuma voz pt-BR disponível no AVSpeechSynthesizer; o coach ficará sem voz.")
        } else {
            logInfo("Voz do coach: ${ptVoice.name} (qualidade ${ptVoice.quality})")
        }
    }

    /** quality: 1 = padrão, 2 = enhanced, 3 = premium. */
    private fun pickBestVoice(): AVSpeechSynthesisVoice? =
        AVSpeechSynthesisVoice.speechVoices()
            .filterIsInstance<AVSpeechSynthesisVoice>()
            .filter { it.language == "pt-BR" }
            .maxByOrNull { it.quality }
            ?: AVSpeechSynthesisVoice.voiceWithLanguage("pt-BR")

    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        onMain {
            val chosen = ptVoice
            if (chosen == null) {
                onDone()
                return@onMain
            }
            activateSession()
            // Cortar a fala atual: o aviso dela fica obsoleto.
            currentDone = null
            currentUtterance = null
            if (synthesizer.speaking) synthesizer.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
            val utterance = AVSpeechUtterance.speechUtteranceWithString(text)
            utterance.voice = chosen
            // 0.5 é a velocidade padrão do iOS (AVSpeechUtteranceDefaultSpeechRate); faixa válida 0..1.
            utterance.rate = (0.5f * voice.rate).coerceIn(0.1f, 1f)
            utterance.pitchMultiplier = voice.pitch.coerceIn(0.5f, 2f)
            currentUtterance = utterance
            currentDone = onDone
            synthesizer.speakUtterance(utterance)
        }
    }

    override fun stop() {
        onMain {
            currentDone = null
            currentUtterance = null
            if (synthesizer.speaking) synthesizer.stopSpeakingAtBoundary(AVSpeechBoundaryImmediate)
            deactivateSession()
        }
    }

    private fun finish(utterance: AVSpeechUtterance) {
        if (utterance != currentUtterance) return
        currentUtterance = null
        val done = currentDone
        currentDone = null
        deactivateSession()
        done?.invoke()
    }

    private fun activateSession() {
        val session = AVAudioSession.sharedInstance()
        val ok = session.setCategory(
            AVAudioSessionCategoryPlayback,
            withOptions = AVAudioSessionCategoryOptionDuckOthers,
            error = null,
        )
        if (!ok) logError("AVAudioSession: não foi possível definir a categoria playback")
        session.setActive(true, error = null)
    }

    private fun deactivateSession() {
        // Avisa os outros apps para voltarem ao volume normal.
        AVAudioSession.sharedInstance().setActive(
            false,
            withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation,
            error = null,
        )
    }

    /** O AVSpeechSynthesizer deve ser usado na thread principal. */
    private fun onMain(block: () -> Unit) {
        if (NSThread.isMainThread) block() else dispatch_async(dispatch_get_main_queue()) { block() }
    }
}

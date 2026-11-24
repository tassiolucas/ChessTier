package app.chesstier.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import java.util.Locale

/**
 * Fala com o `TextToSpeech` do Android em pt-BR.
 *
 * Escolhe a melhor voz pt-BR instalada (maior qualidade, de preferência offline) e pede foco de áudio
 * com ducking: a música de outros apps abaixa enquanto o coach fala e volta ao normal depois.
 * Se o pacote de voz pt-BR não existir, [available] fica false e o motivo vai para o log.
 */
class AndroidSpeechEngine(context: Context) : SpeechEngine {
    private class Request(val text: String, val voice: VoiceSpec, val onDone: () -> Unit)

    private val app = context.applicationContext
    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val locale = Locale("pt", "BR")
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val handler = Handler(Looper.getMainLooper())
    private val abandonRunnable = Runnable { abandonFocus() }

    private val lock = Any()
    private var tts: TextToSpeech? = null
    private var ready = false

    @Volatile
    private var failed = false

    // Fala pedida antes de o TextToSpeech terminar de iniciar.
    private var waiting: Request? = null
    private var utteranceCounter = 0
    private var currentId: String? = null
    private var currentDone: (() -> Unit)? = null
    private var focusRequest: AudioFocusRequest? = null

    // Otimista até o motor dizer o contrário (a inicialização é assíncrona).
    override val available: Boolean get() = !failed

    init {
        tts = TextToSpeech(app) { status -> onInit(status) }
    }

    private fun onInit(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            logError("TextToSpeech não iniciou (status=$status)")
            failed = true
            return
        }
        val support = engine.isLanguageAvailable(locale)
        if (support == TextToSpeech.LANG_MISSING_DATA || support == TextToSpeech.LANG_NOT_SUPPORTED) {
            logInfo("Aviso: voz pt-BR não instalada no TextToSpeech (código $support); o coach ficará sem voz.")
            failed = true
            return
        }
        engine.language = locale
        engine.setAudioAttributes(attributes)
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) = finish(utteranceId)

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finish(utteranceId)
                override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId)
                override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId)
            },
        )
        val toSpeak = synchronized(lock) {
            ready = true
            waiting.also { waiting = null }
        }
        toSpeak?.let { speak(it.text, it.voice, it.onDone) }
        // getVoices() é binder síncrono: fora da Main (#607). Até a voz chegar, fala com a padrão; vale da próxima fala em diante.
        BackgroundVoicePicker(
            load = { pickBestVoice(engine) },
            onPicked = { voice ->
                if (voice != null) {
                    engine.voice = voice
                    logInfo("Voz do coach: ${voice.name} (qualidade ${voice.quality}, rede=${voice.isNetworkConnectionRequired})")
                }
            },
        ).start()
    }

    /** Maior qualidade primeiro; entre iguais, a que não precisa de rede. Chamar só fora da Main. */
    private fun pickBestVoice(engine: TextToSpeech): Voice? = runCatching {
        engine.voices.orEmpty()
            .filter { it.locale.language == locale.language && it.locale.country == locale.country }
            .filter { !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            .sortedWith(
                compareByDescending<Voice> { it.quality }
                    .thenBy { it.isNetworkConnectionRequired },
            )
            .firstOrNull()
    }.getOrNull()

    override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
        val engine = tts
        if (failed || engine == null) {
            onDone()
            return
        }
        val id: String
        synchronized(lock) {
            if (!ready) {
                // Só a fala mais recente importa até o motor ficar pronto.
                waiting?.onDone?.invoke()
                waiting = Request(text, voice, onDone)
                return
            }
            // QUEUE_FLUSH abaixo corta a fala anterior; o aviso dela fica obsoleto.
            id = "chesstier-${++utteranceCounter}"
            currentId = id
            currentDone = onDone
        }
        requestFocus()
        engine.setSpeechRate(voice.rate.coerceIn(0.5f, 2f))
        engine.setPitch(voice.pitch.coerceIn(0.5f, 2f))
        val result = engine.speak(text.take(TextToSpeech.getMaxSpeechInputLength()), TextToSpeech.QUEUE_FLUSH, null, id)
        if (result != TextToSpeech.SUCCESS) {
            logError("TextToSpeech.speak falhou (código $result)")
            finish(id)
        }
    }

    override fun stop() {
        synchronized(lock) {
            currentId = null
            currentDone = null
            waiting = null
        }
        tts?.stop()
        abandonFocus()
    }

    private fun finish(utteranceId: String?) {
        val done = synchronized(lock) {
            if (utteranceId == null || utteranceId != currentId) return
            currentId = null
            currentDone.also { currentDone = null }
        }
        // Mantém o foco entre falas em sequência: só devolve se nada novo vier logo em seguida.
        handler.postDelayed(abandonRunnable, FOCUS_HOLD_MS)
        done?.invoke()
    }

    private fun requestFocus() {
        handler.removeCallbacks(abandonRunnable)
        synchronized(lock) {
            if (focusRequest != null) return
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .setOnAudioFocusChangeListener { }
                .build()
            audioManager.requestAudioFocus(request)
            focusRequest = request
        }
    }

    private fun abandonFocus() {
        handler.removeCallbacks(abandonRunnable)
        synchronized(lock) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            focusRequest = null
        }
    }

    private companion object {
        /** Tempo que o foco de áudio fica retido depois de uma fala, para a música não subir entre falas seguidas. */
        const val FOCUS_HOLD_MS = 1_500L
    }
}

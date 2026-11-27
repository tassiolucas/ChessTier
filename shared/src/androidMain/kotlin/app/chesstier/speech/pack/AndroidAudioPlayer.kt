package app.chesstier.speech.pack

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import app.chesstier.platform.logError

/**
 * Toca o MP3 do pacote com `MediaPlayer`, com o mesmo foco de áudio com ducking do `AndroidSpeechEngine`.
 * Um arquivo ruim ou ilegível não lança: devolve `onFinished(false)` e o motor cai no TTS.
 */
class AndroidAudioPlayer(context: Context) : AudioPlayer {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val lock = Any()
    private var current: MediaPlayer? = null
    private var token = 0
    private var focusRequest: AudioFocusRequest? = null

    @Volatile
    private var volume = 1f

    override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) {
        val mine = synchronized(lock) {
            releaseLocked()
            ++token
        }
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(attributes)
            player.setDataSource(ref.path)
            player.setOnCompletionListener { finish(mine, player, true, onFinished) }
            player.setOnErrorListener { _, what, extra ->
                logError("MediaPlayer falhou (what=$what, extra=$extra)")
                finish(mine, player, false, onFinished)
                true
            }
            player.setVolume(volume, volume)
            player.setOnPreparedListener {
                if (synchronized(lock) { token == mine }) it.start()
            }
            synchronized(lock) {
                current = player
                requestFocusLocked()
            }
            player.prepareAsync()
        } catch (e: Exception) {
            logError("Não consegui tocar ${ref.path}", e)
            finish(mine, player, false, onFinished)
        }
    }

    override fun setVolume(volume: Float) {
        this.volume = volume.coerceIn(0f, 1f)
        synchronized(lock) { current?.let { runCatching { it.setVolume(this.volume, this.volume) } } }
    }

    override fun stop() {
        synchronized(lock) {
            token++ // o aviso de fim da fala cortada fica obsoleto
            releaseLocked()
        }
    }

    private fun finish(mine: Int, player: MediaPlayer, played: Boolean, onFinished: (Boolean) -> Unit) {
        val own = synchronized(lock) {
            if (token != mine) {
                false
            } else {
                releaseLocked()
                true
            }
        }
        if (!own) runCatching { player.release() }
        if (own) onFinished(played)
    }

    private fun releaseLocked() {
        current?.let { runCatching { it.release() } }
        current = null
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private fun requestFocusLocked() {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { }
            .build()
        audioManager.requestAudioFocus(request)
        focusRequest = request
    }
}

package app.chesstier.speech.pack

import app.chesstier.platform.logError
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.Foundation.NSThread
import platform.Foundation.NSURL
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Toca o MP3 do pacote com `AVAudioPlayer`, numa sessão de áudio playback + duckOthers.
 * Arquivo ilegível ou erro de decodificação viram `onFinished(false)`: o motor cai no TTS.
 */
@OptIn(ExperimentalForeignApi::class)
class IosAudioPlayer : AudioPlayer {
    private var player: AVAudioPlayer? = null
    private var onFinished: ((Boolean) -> Unit)? = null

    private val delegate = object : NSObject(), AVAudioPlayerDelegateProtocol {
        override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) {
            finish(player, successfully)
        }

        override fun audioPlayerDecodeErrorDidOccur(player: AVAudioPlayer, error: platform.Foundation.NSError?) {
            finish(player, false)
        }
    }

    override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) {
        onMain {
            // Cortar a fala atual: o aviso dela fica obsoleto.
            this.onFinished = null
            player?.stop()
            player = null
            val next = AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(ref.path), error = null)
            if (next == null) {
                logError("AVAudioPlayer não abriu ${ref.path}")
                onFinished(false)
                return@onMain
            }
            next.delegate = delegate
            activateSession()
            player = next
            this.onFinished = onFinished
            if (!next.play()) finish(next, false)
        }
    }

    override fun stop() {
        onMain {
            onFinished = null
            player?.stop()
            player = null
            deactivateSession()
        }
    }

    private fun finish(finished: AVAudioPlayer, played: Boolean) {
        if (finished != player) return
        player = null
        val done = onFinished
        onFinished = null
        deactivateSession()
        done?.invoke(played)
    }

    private fun activateSession() {
        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryPlayback, withOptions = AVAudioSessionCategoryOptionDuckOthers, error = null)
        session.setActive(true, error = null)
    }

    private fun deactivateSession() {
        AVAudioSession.sharedInstance().setActive(
            false,
            withOptions = AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation,
            error = null,
        )
    }

    private fun onMain(block: () -> Unit) {
        if (NSThread.isMainThread) block() else dispatch_async(dispatch_get_main_queue()) { block() }
    }
}

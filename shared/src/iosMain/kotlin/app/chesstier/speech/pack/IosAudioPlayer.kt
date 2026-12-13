package app.chesstier.speech.pack

import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDuckOthers
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.setActive
import platform.Foundation.NSThread
import app.chesstier.assets.IOS_TAG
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
            logError("AVAudioPlayer erro de decodificação: ${error?.localizedDescription}", tag = IOS_TAG)
            finish(player, false)
        }
    }

    override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) {
        onMain {
            // Cortar a fala atual: o aviso dela fica obsoleto.
            this.onFinished = null
            player?.stop()
            player = null
            val exists = NSFileManager.defaultManager.fileExistsAtPath(ref.path)
            val next = memScoped {
                val err = alloc<kotlinx.cinterop.ObjCObjectVar<NSError?>>()
                AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(ref.path), error = err.ptr)
                    ?: null.also { logError("AVAudioPlayer não abriu (existe=$exists) ${ref.path.substringAfterLast('/')}: ${err.value?.localizedDescription}", tag = IOS_TAG) }
            }
            if (next == null) {
                onFinished(false)
                return@onMain
            }
            next.delegate = delegate
            activateSession()
            player = next
            this.onFinished = onFinished
            val started = next.play()
            logInfo("AVAudioPlayer play=$started duração=${next.duration}s", IOS_TAG)
            if (!started) finish(next, false)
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
        memScoped {
            val err = alloc<kotlinx.cinterop.ObjCObjectVar<NSError?>>()
            if (!session.setCategory(AVAudioSessionCategoryPlayback, withOptions = AVAudioSessionCategoryOptionDuckOthers, error = err.ptr)) {
                logError("AVAudioSession setCategory falhou: ${err.value?.localizedDescription}", tag = IOS_TAG)
            }
            if (!session.setActive(true, error = err.ptr)) {
                logError("AVAudioSession setActive falhou: ${err.value?.localizedDescription}", tag = IOS_TAG)
            }
        }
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

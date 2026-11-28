package app.chesstier.platform

import android.util.Log

actual fun logInfo(message: String, tag: String) {
    Log.i(tag, message)
}

actual fun logError(message: String, error: Throwable?, tag: String) {
    Log.e(tag, message, error)
}

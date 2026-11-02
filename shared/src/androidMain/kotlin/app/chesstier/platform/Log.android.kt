package app.chesstier.platform

import android.util.Log

private const val TAG = "ChessTier"

actual fun logInfo(message: String) {
    Log.i(TAG, message)
}

actual fun logError(message: String, error: Throwable?) {
    Log.e(TAG, message, error)
}

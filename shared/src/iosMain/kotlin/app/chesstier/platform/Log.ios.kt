package app.chesstier.platform

actual fun logInfo(message: String, tag: String) {
    println("[$tag] $message")
}

actual fun logError(message: String, error: Throwable?, tag: String) {
    println("[$tag] ERRO $message ${error?.message ?: ""}")
}

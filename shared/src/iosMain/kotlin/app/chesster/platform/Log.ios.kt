package app.chesster.platform

actual fun logInfo(message: String) {
    println("[ChessTer] $message")
}

actual fun logError(message: String, error: Throwable?) {
    println("[ChessTer] ERRO $message ${error?.message ?: ""}")
}

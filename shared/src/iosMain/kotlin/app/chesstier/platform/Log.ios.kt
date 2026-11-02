package app.chesstier.platform

actual fun logInfo(message: String) {
    println("[ChessTier] $message")
}

actual fun logError(message: String, error: Throwable?) {
    println("[ChessTier] ERRO $message ${error?.message ?: ""}")
}

package app.chesstier.platform

/** Log de diagnóstico (logcat no Android, stdout no JVM/iOS). Tag fixa: "ChessTier". */
expect fun logInfo(message: String)

expect fun logError(message: String, error: Throwable? = null)

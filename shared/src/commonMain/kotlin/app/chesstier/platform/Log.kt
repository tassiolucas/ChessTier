package app.chesstier.platform

/** Log de diagnóstico (logcat no Android, stdout no JVM/iOS). Tag padrão: "ChessTier"; subsistemas usam "ChessTier/<Nome>". */
expect fun logInfo(message: String, tag: String = "ChessTier")

expect fun logError(message: String, error: Throwable? = null, tag: String = "ChessTier")

package app.chesstier.platform

import platform.Foundation.NSLog

/**
 * Vai para o log unificado do sistema (Console.app / `log stream`), não só para o stdout: `println` num app instalado
 * pelo TestFlight, sem o Xcode ligado, não aparece em lugar nenhum. A mensagem é o próprio formato do NSLog (com `%` escapado),
 * porque NSLog com argumento `%@` mostraria `<private>`.
 */
internal fun osLog(line: String) = NSLog(line.replace("%", "%%"))

actual fun logInfo(message: String, tag: String) {
    osLog("[$tag] $message")
}

actual fun logError(message: String, error: Throwable?, tag: String) {
    osLog("[$tag] ERRO $message ${error?.message ?: ""}")
}

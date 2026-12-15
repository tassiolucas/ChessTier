@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package app.chesstier.platform

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.setUnhandledExceptionHook
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.staticCFunction
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSException
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSSetUncaughtExceptionHandler
import platform.Foundation.NSString
import platform.Foundation.NSUserDomainMask
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

private const val CRASH_TAG = "ChessTier/iOS"
private const val CRASH_FILE = "crash-last.txt"

private fun crashFilePath(): String? =
    (NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).firstOrNull() as? String)?.let { "$it/$CRASH_FILE" }

/** Grava o relatório no log (uma linha por linha do texto) e em Library/Caches/crash-last.txt. Nunca lança. */
internal fun recordCrash(report: String) {
    runCatching { report.lineSequence().forEach { osLog("[$CRASH_TAG] $it") } }
    runCatching { crashFilePath()?.let { NSString.create(string = report).writeToFile(it, atomically = true, encoding = NSUTF8StringEncoding, error = null) } }
}

/**
 * AC-REL-14: instala os dois ganchos de crash antes de qualquer outra coisa do app: o hook de exceção Kotlin não tratada
 * (coroutine ou thread) e o de NSException do Objective-C. Depois que o hook roda o processo ainda termina; a diferença é
 * que a causa fica registrada. Chamar uma vez, no começo de MainViewController.
 */
@OptIn(ExperimentalNativeApi::class, ExperimentalForeignApi::class)
fun installCrashHandlers() {
    setUnhandledExceptionHook { error -> recordCrash(formatCrashReport("kotlin-nao-tratada", error)) }
    NSSetUncaughtExceptionHandler(staticCFunction { exception: NSException? ->
        recordCrash("CRASH [nsexception] ${exception?.name}: ${exception?.reason}\n${exception?.callStackSymbols?.joinToString("\n")}")
    })
}

/** [CrashStore] em Library/Caches/crash-last.txt: lido pela tela "O app fechou na última vez" na abertura seguinte. */
class FileCrashStore : CrashStore {
    override fun read(): String? = runCatching {
        val path = crashFilePath() ?: return null
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) return null
        NSString.stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null)?.toString()
    }.getOrNull()

    override fun clear() {
        runCatching { crashFilePath()?.let { NSFileManager.defaultManager.removeItemAtPath(it, error = null) } }
    }
}

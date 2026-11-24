package app.chesstier

import android.app.Application
import android.os.Process
import android.os.SystemClock
import app.chesstier.platform.StartupTrace

/**
 * #601: opens the cold-start trace. The marks are ms since the process began (`Process.getStartElapsedRealtime`), so the
 * first one already shows what ran before our code (zygote, providers). Nothing else happens here: no disk, no Firebase.
 * Read the log with `adb logcat -s ChessTier | grep Startup`.
 */
class ChessTierApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        trace.mark("application:onCreate")
    }

    companion object {
        val trace = StartupTrace(
            clock = { SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime() },
            threadName = { Thread.currentThread().name },
        )
    }
}

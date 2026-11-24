package app.chesstier.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * #601: time marks of the cold start, in ms since the process began. Each mark is logged as `Startup <label> +<ms> ms (<thread>)`
 * so a logcat (`adb logcat -s ChessTier | grep Startup`) shows what ran on which thread and how long it took.
 * [clock] is injected: Android passes the time since the process start, tests pass a fake.
 */
class StartupTrace(
    private val clock: () -> Long,
    private val threadName: () -> String = { "?" },
    private val sink: (String) -> Unit = ::logInfo,
) {
    private val marks = MutableStateFlow<List<Mark>>(emptyList())

    data class Mark(val label: String, val atMs: Long, val thread: String)

    fun mark(label: String) {
        val m = Mark(label, clock(), threadName())
        marks.update { it + m }
        sink("Startup ${m.label} +${m.atMs} ms (${m.thread})")
    }

    /** Runs [block], marking `<label>:start` and `<label>:end` so the log shows its duration and thread. */
    inline fun <T> span(label: String, block: () -> T): T {
        mark("$label:start")
        try { return block() } finally { mark("$label:end") }
    }

    fun snapshot(): List<Mark> = marks.value
}

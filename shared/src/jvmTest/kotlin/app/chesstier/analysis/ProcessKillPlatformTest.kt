package app.chesstier.analysis

import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Processo falso que se comporta como o do Android: `destroyForcibly()` é só `destroy()` (nenhum SIGKILL) e um processo
 * congelado segue vivo; só [die] (o SIGKILL da plataforma) o mata. [destroyBlocks] imita o close do stdin num pipe cheio.
 */
private class AndroidLikeProcess(
    private val text: String = "Process[pid=4242, hasExited=false]",
    private val dieOnDestroy: Boolean = false,
    private val destroyBlocks: Boolean = false,
) : Process() {
    @Volatile private var alive = true
    private val dead = CountDownLatch(1)
    val destroyCalls = java.util.concurrent.atomic.AtomicInteger()

    fun die() { alive = false; dead.countDown() }
    override fun destroy() {
        destroyCalls.incrementAndGet()
        if (dieOnDestroy) die()
        if (destroyBlocks) dead.await(15, TimeUnit.SECONDS) // bloqueia até a morte; o watchdog evita travar o build
    }
    override fun isAlive() = alive
    override fun waitFor(timeout: Long, unit: TimeUnit): Boolean = dead.await(timeout, unit)
    override fun waitFor(): Int { dead.await(); return 0 }
    override fun exitValue(): Int = if (alive) throw IllegalThreadStateException() else 0
    override fun getOutputStream(): OutputStream = OutputStream.nullOutputStream()
    override fun getInputStream(): InputStream = InputStream.nullInputStream()
    override fun getErrorStream(): InputStream = InputStream.nullInputStream()
    override fun toString() = text
}

// AC-JOG-18 (critério 9, QA do #1020): no Android destroyForcibly() não manda SIGKILL; a morte forçada vem da plataforma, com o pid certo.
class ProcessKillPlatformTest {
    private class Recorder(val process: AndroidLikeProcess, val kills: MutableList<Int> = mutableListOf(), val logs: MutableList<String> = mutableListOf()) {
        fun kill(ownPid: Int = 1): Boolean = killProcess(
            process, graceMs = 100, killWaitMs = 1_000, ownPid = ownPid, log = { logs += it },
            hardKill = { pid -> kills += pid; process.die() },
        )
    }

    @Test fun aProcessThatSurvivesDestroyGetsThePlatformKillWithItsPid() {
        val r = Recorder(AndroidLikeProcess())
        assertTrue(r.kill(), "must be dead")
        assertEquals(listOf(4242), r.kills)
    }

    @Test fun theForcedKillIsNotCalledWhenTheProcessLeavesOnItsOwn() {
        val r = Recorder(AndroidLikeProcess(dieOnDestroy = true))
        assertTrue(r.kill())
        assertEquals(emptyList(), r.kills)
    }

    @Test fun aBlockedDestroyDoesNotBlockTheCallerAndTheKillStillHappens() {
        val r = Recorder(AndroidLikeProcess(destroyBlocks = true))
        val t0 = System.nanoTime()
        assertTrue(r.kill())
        assertTrue(System.nanoTime() - t0 < TimeUnit.SECONDS.toNanos(5), "bounded although destroy() blocks")
        assertEquals(listOf(4242), r.kills)
    }

    @Test fun neverKillsTheAppItselfOrAnInvalidPidAndSaysSo() {
        val own = Recorder(AndroidLikeProcess("Process[pid=4242, hasExited=false]"))
        assertFalse(own.kill(ownPid = 4242))
        assertEquals(emptyList(), own.kills)
        val zero = Recorder(AndroidLikeProcess("Process[pid=0, hasExited=false]"))
        assertFalse(zero.kill())
        assertEquals(emptyList(), zero.kills)
        assertTrue(own.logs.isNotEmpty() && zero.logs.isNotEmpty(), "must not pretend success silently")
        own.process.die(); zero.process.die()
    }

    @Test fun anUnreadablePidIsLoggedAndNothingIsKilled() {
        for (text in listOf("com.example.Weird@1f", "Process[hasExited=false]", "Process[pid=abc, hasExited=false]", "Process[pid=99999999999, hasExited=false]", "Process[pid=-5, hasExited=false]")) {
            val r = Recorder(AndroidLikeProcess(text))
            assertFalse(r.kill(), text)
            assertEquals(emptyList(), r.kills, text)
            assertTrue(r.logs.any { "pid" in it }, "log for '$text'")
            r.process.die()
        }
    }

    @Test fun readsThePidFromBothToStringFormats() {
        assertEquals(123, pidFromToString("Process[pid=123, hasExited=false]"))
        assertEquals(77, pidFromToString("Process[pid=77, exitValue=\"not exited\"]"))
        assertEquals(5, pidFromToString("Process[pid=5]"))
        assertNull(pidFromToString("Process[pid=123, hasExited=true]"), "an exited (reaped) process is never targeted")
        assertNull(pidFromToString("garbage"))
        assertNull(pidFromToString(""))
    }
}

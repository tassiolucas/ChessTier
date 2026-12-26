package app.chesstier.analysis

import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assumptions.assumeTrue
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// AC-JOG-18 (critério 9, QA do #1020): matar o analista por estouro tem que matar de verdade, mesmo congelado (SIGSTOP) ou ignorando SIGTERM.
class ProcessKillTest {
    private val started = mutableListOf<Process>()

    @AfterTest fun cleanUp() { started.forEach { it.destroyForcibly() } }

    private fun sh(script: String): Process {
        assumeTrue(File("/bin/sh").exists())
        return ProcessBuilder("/bin/sh", "-c", script).redirectErrorStream(true).start().also { started += it }
    }

    @Test fun processThatIgnoresSigtermIsKilled() {
        val p = sh("trap '' TERM; while :; do sleep 1; done")
        Thread.sleep(300) // deixa o trap valer antes do SIGTERM
        p.destroy() // o que o analista fazia: o processo segue vivo
        assertFalse(p.waitFor(500, TimeUnit.MILLISECONDS), "premise: SIGTERM alone does not kill it")
        assertTrue(killProcess(p), "killProcess must kill it")
        assertFalse(p.isAlive)
    }

    @Test fun frozenProcessIsKilledAndNothingBlocksWithoutLimit() {
        val p = sh("kill -STOP \$\$") // congela a si mesmo: SIGTERM fica pendente
        Thread.sleep(300)
        val t0 = System.nanoTime()
        assertTrue(killProcess(p), "a frozen process must die")
        assertFalse(p.isAlive)
        assertTrue(System.nanoTime() - t0 < TimeUnit.SECONDS.toNanos(5), "bounded")
    }
}

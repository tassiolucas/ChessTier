package app.chesstier.ci

import org.junit.Assume.assumeTrue
import kotlin.test.Test

/**
 * Autoteste do timeout por teste do `desktopTest` (composeApp/build.gradle.kts, -PperTestTimeoutSec). Sem critério de aceite do
 * Dono: é infraestrutura de CI. Fica inerte (pulado) e só trava de propósito quando `scripts/ci/test-per-test-timeout.sh`
 * liga WATCHDOG_SELFTEST=1: sem o watchdog essa rodada nunca termina; com ele, falha em segundos nomeando este teste.
 */
class WatchdogSelfTest {
    @Test fun hangsForeverOnlyWhenSelfTestIsOn() {
        assumeTrue(System.getenv("WATCHDOG_SELFTEST") == "1")
        while (true) Thread.sleep(1_000)
    }
}

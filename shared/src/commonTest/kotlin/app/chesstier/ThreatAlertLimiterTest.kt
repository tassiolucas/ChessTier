package app.chesstier

import app.chesstier.coach.threat.ThreatAlertLimiter
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThreatAlertLimiterTest {
    @Test fun firstAlertIsAllowed() = assertTrue(ThreatAlertLimiter(6).tryAlert(4))

    @Test fun staysQuietInsideTheGap() {
        val l = ThreatAlertLimiter(6)
        assertTrue(l.tryAlert(4))
        assertFalse(l.tryAlert(6))
        assertFalse(l.tryAlert(9))
    }

    @Test fun alertsAgainOnceTheGapPassed() {
        val l = ThreatAlertLimiter(6)
        l.tryAlert(4)
        assertTrue(l.tryAlert(10))
        assertFalse(l.tryAlert(12))
    }

    @Test fun resetStartsOver() {
        val l = ThreatAlertLimiter(6)
        l.tryAlert(4)
        l.reset()
        assertTrue(l.tryAlert(2))
    }
}

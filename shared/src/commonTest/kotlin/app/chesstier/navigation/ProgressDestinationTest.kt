package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AC-AUL-33: a tela "Meu progresso" abre pelo alvo de dev `progress` e sobrevive ao estado salvo. */
class ProgressDestinationTest {
    @Test fun devTargetOpensProgressOverHome_ACAUL33() {
        val stack = LaunchTarget.resolve("progress")!!
        assertEquals(Destination.Progress, stack.current)
        assertEquals(Destination.Home, stack.pop().current)
    }

    @Test fun targetTakesNoExtraSegment_ACAUL33() {
        assertNull(LaunchTarget.resolve("progress/1"))
    }

    @Test fun keyRoundTrips_ACAUL33() {
        assertEquals(Destination.Progress, Destination.fromKey(Destination.Progress.key))
    }
}

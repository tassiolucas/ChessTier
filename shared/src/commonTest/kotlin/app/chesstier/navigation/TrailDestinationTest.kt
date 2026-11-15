package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class TrailDestinationTest {
    @Test
    fun `trail destination survives a saved-state round trip`() {
        assertEquals(Destination.Trail, Destination.fromKey(Destination.Trail.key))
    }

    @Test
    fun `trail stop destination survives a saved-state round trip`() {
        assertEquals(Destination.TrailStop(8), Destination.fromKey(Destination.TrailStop(8).key))
        assertEquals(null, Destination.fromKey("trail-stop:0"))
        assertEquals(null, Destination.fromKey("trail-stop:x"))
    }
}

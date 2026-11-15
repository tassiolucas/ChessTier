package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class TrailDestinationTest {
    @Test
    fun `trail destination survives a saved-state round trip`() {
        assertEquals(Destination.Trail, Destination.fromKey(Destination.Trail.key))
    }
}

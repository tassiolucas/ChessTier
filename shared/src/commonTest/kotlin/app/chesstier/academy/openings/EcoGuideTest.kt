package app.chesstier.academy.openings

import kotlin.test.Test
import kotlin.test.assertEquals

class EcoGuideTest {
    @Test fun volumesAreAThroughE() = assertEquals(listOf("A", "B", "C", "D", "E"), EcoGuide.letters)

    @Test fun rangeCoversTheWholeVolume() {
        assertEquals("A00–A99", EcoGuide.range("A"))
        assertEquals("E00–E99", EcoGuide.range("E"))
    }
}

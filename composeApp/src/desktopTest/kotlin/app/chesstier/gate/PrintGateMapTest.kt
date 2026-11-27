package app.chesstier.gate

import kotlin.test.Test
import kotlin.test.assertEquals

/** Not a screen test (no print): the gate must cover EVERY screen of the QA map, and every screen must belong to a test class. */
class PrintGateMapTest {
    @Test
    fun everyScreenOfTheMapHasPrintsAndAClass() {
        val ids = GateGroups.tabOf.keys
        assertEquals(emptyList(), ids.filter { it !in GateScreens.byId }, "telas do mapa sem print no gate (acrescente em GateScreens)")
        assertEquals(emptyList(), GateScreens.byId.keys.filter { it !in ids }, "prints de tela que não está no mapa")
        val covered = GateGroups.inicio + GateGroups.jogoLivre + GateGroups.licoes + GateGroups.academia
        assertEquals(emptyList(), GateGroups.tabOf.values.filter { it !in covered }.distinct(), "aba do mapa sem classe de teste")
        assertEquals(emptyList(), GateScreens.byId.values.flatten().filter { it.direct == null && it.stack == null }.map { it.id })
    }
}

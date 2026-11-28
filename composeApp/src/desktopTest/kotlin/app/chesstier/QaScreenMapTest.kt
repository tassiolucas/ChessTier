package app.chesstier

import app.chesstier.navigation.LaunchTarget
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every deep link of the QA screen map (`docs/qa/mapa-de-telas.json`, walked by `scripts/qa/walk.sh`) must open a screen. */
class QaScreenMapTest {
    private val map = File("../docs/qa/mapa-de-telas.json").readText()
    private val devTargets = Regex("\"dev\":\\s*\"([^\"]+)\"").findAll(map).map { it.groupValues[1] }.toList()

    @Test
    fun `the map lists deep links`() {
        assertTrue(devTargets.size >= 20, "found ${devTargets.size}")
    }

    @Test
    fun `every dev target of the map resolves to a back stack`() {
        assertEquals(emptyList(), devTargets.filter { LaunchTarget.resolve(it) == null })
    }
}

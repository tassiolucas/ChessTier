package app.chesstier.mistakes

import app.chesstier.data.InMemoryKeyValueStore
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The log the emulator scenario seeds (scripts/emulator/mistake_log.json, #568) is one the app accepts: all five due, none dropped at the boundary. */
class EmulatorMistakeLogTest {
    @Test fun seededLogLoadsWithEveryPositionDue() {
        val store = InMemoryKeyValueStore().also { it.putString("mistake_log", File("../scripts/emulator/mistake_log.json").readText()) }
        val log = MistakeStore(store).load()
        assertEquals(5, log.size)
        assertEquals(5, log.due(day = 20_000).size)
        assertEquals(5, log.entries.map { it.bestUci.take(2) }.toSet().size, "each position needs its own from-square")
    }
}

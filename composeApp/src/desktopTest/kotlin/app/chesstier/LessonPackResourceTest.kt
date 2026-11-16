package app.chesstier

import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The floor packs packaged as app resources (what the device really reads). */
class LessonPackResourceTest {
    @Test fun allTwelveFloorsLoadFromResources() = runBlocking {
        for (floor in 1..12) {
            val pack = assertNotNull(withContext(Dispatchers.Default) { readLessonPack(floor) })
            assertEquals(floor, pack.floor)
            assertTrue(pack.positions.isNotEmpty())
        }
    }

    @Test fun aFloorWithoutPackIsNull() = runBlocking {
        assertNull(withContext(Dispatchers.Default) { readLessonPack(13) })
    }
}

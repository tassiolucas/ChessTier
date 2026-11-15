package app.chesstier.dev

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.journey.FloorProgress
import app.chesstier.trail.Trail
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DevFacadeTest {
    private fun facade(repo: InMemoryProgressRepository = InMemoryProgressRepository()) =
        TrainingFacade(board = MockChessnutBoard(), progress = repo, random = Random(1))

    @Test fun devModeIsOffUntilTheShake() {
        val f = facade()
        assertFalse(f.devMode.value)
        f.onDevShake()
        assertTrue(f.devMode.value && f.devPanelOpen.value)
        f.closeDevPanel()
        assertTrue(f.devMode.value && !f.devPanelOpen.value)
        f.disableDevMode()
        assertFalse(f.devMode.value)
    }

    @Test fun trailShortcutsPersistAndReset() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.devCompleteTrailUpTo(Trail.SARAH.stops.size)
        assertTrue(f.trail.value.bossUnlocked(Trail.SARAH))
        assertEquals(Trail.SARAH.stops.size, repo.getTrail().completed)
        f.devResetTrail()
        assertEquals(0, f.trail.value.completed)
        assertEquals(0, repo.getTrail().completed)
    }

    @Test fun unlockAllFloorsPersists() = runTest {
        val repo = InMemoryProgressRepository()
        val f = facade(repo)
        f.devUnlockAllFloors()
        assertTrue(f.journey.value.floors.none { it == FloorProgress.Locked })
        assertTrue(repo.getJourney().floors.none { it == FloorProgress.Locked })
    }
}

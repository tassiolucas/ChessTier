package app.chesstier.dev

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.puzzle.PuzzleBank
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-DEV-04: the shake opens the Dev Mode in the Play internal build (key on, not debuggable) and in no other release. */
class DevShakeGestureTest {
    private suspend fun facade() = TrainingFacade(
        board = MockChessnutBoard(), progress = LocalProgressRepository(InMemoryKeyValueStore()),
        random = Random(1), puzzleBank = PuzzleBank(emptyList()),
    ).also { it.initialize() }

    /** Three hard jolts inside one second, as the accelerometer would report a shake. */
    private fun DevShakeGesture.shake() { for (i in 0 until 3) onSample(1_000L + i * 200, 40f, 0f, 0f) }

    @Test fun `AC-DEV-04 internal test build, not debuggable, key on - the shake asks for the Dev Mode and confirming opens everything`() = runTest {
        val f = facade()
        val gesture = DevShakeGesture(debuggable = false, devModeBuild = true, onShake = f::onDevShake)
        gesture.shake()
        assertTrue(f.devPrompt.value)
        f.confirmDevMode()
        assertTrue(f.devMode.value)
    }

    @Test fun `AC-DEV-04 production build, not debuggable, key off - the shake does nothing`() = runTest {
        val f = facade()
        val gesture = DevShakeGesture(debuggable = false, devModeBuild = false, onShake = f::onDevShake)
        gesture.shake()
        assertFalse(gesture.enabled)
        assertFalse(f.devPrompt.value || f.devMode.value)
    }

    @Test fun `AC-DEV-04 debug build keeps the shake with or without the key`() = runTest {
        for (key in listOf(false, true)) {
            val f = facade()
            DevShakeGesture(debuggable = true, devModeBuild = key, onShake = f::onDevShake).shake()
            assertTrue(f.devPrompt.value, "key=$key")
        }
    }
}

package app.chesstier

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.puzzle.GamePuzzle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Game puzzles survive a restart, are not duplicated, and finding a missed one upgrades it (#65). */
class GamePuzzleStorageTest {
    private val fen = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
    private val missed = GamePuzzle(fen, "h5f7", Concept.CHECKMATE, found = false)

    @Test
    fun savedOnceAndKeptAcrossRestart() = runTest {
        val store = InMemoryKeyValueStore()
        val repo = LocalProgressRepository(store)
        assertTrue(repo.recordGamePuzzle(missed))
        assertFalse(repo.recordGamePuzzle(missed.copy(fen = fen.replace("4 4", "9 9"))))
        assertEquals(listOf(missed), LocalProgressRepository(store).gamePuzzles())
    }

    @Test
    fun findingAMissedPuzzleUpgradesIt() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.recordGamePuzzle(missed)
        assertTrue(repo.recordGamePuzzle(missed.copy(found = true)))
        assertEquals(listOf(missed.copy(found = true)), repo.gamePuzzles())
        assertFalse(repo.recordGamePuzzle(missed))
    }
}

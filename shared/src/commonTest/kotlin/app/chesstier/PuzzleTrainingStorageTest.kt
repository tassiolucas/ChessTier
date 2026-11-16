package app.chesstier

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.puzzle.PuzzleRating
import app.chesstier.puzzle.PuzzleTraining
import app.chesstier.puzzle.ReviewEntry
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Review agenda, training rating and solved puzzles survive a restart; old saved data still loads (#66). */
class PuzzleTrainingStorageTest {
    private val training = PuzzleTraining(
        rating = PuzzleRating(1620.5, 80.0),
        reviews = listOf(ReviewEntry("p1", stage = 1, dueDay = 20_000L)),
        solved = setOf("p1", "p2"),
    )

    @Test
    fun savedTrainingIsKeptAcrossRestart() = runTest {
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).savePuzzleTraining(training)
        assertEquals(training, LocalProgressRepository(store).getPuzzleTraining())
    }

    @Test
    fun dataSavedBeforeTheFeatureReadsAsEmptyTraining() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        assertEquals(PuzzleTraining(), repo.getPuzzleTraining())
    }

    @Test
    fun partialOrUnknownFieldsFallBackToDefaults() = runTest {
        val store = InMemoryKeyValueStore()
        store.putString("puzzle-training.v1", """{"solved":["p9"],"future":1}""")
        assertEquals(PuzzleTraining(solved = setOf("p9")), LocalProgressRepository(store).getPuzzleTraining())
    }

    @Test
    fun corruptedTrainingReadsAsEmpty() = runTest {
        val store = InMemoryKeyValueStore()
        store.putString("puzzle-training.v1", "{not json")
        assertEquals(PuzzleTraining(), LocalProgressRepository(store).getPuzzleTraining())
    }
}

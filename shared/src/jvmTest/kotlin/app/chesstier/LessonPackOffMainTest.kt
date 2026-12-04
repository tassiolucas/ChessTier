package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #568: "Próxima posição" in a lesson stop parsed the floor's pack (every row replays its moves) on the caller, Main,
 * on every tap: ANR, the same cause as #547. The pack is now read off the caller and kept.
 */
class LessonPackOffMainTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"
    private val main = Executors.newSingleThreadExecutor { Thread(it, "fake-main") }.asCoroutineDispatcher()
    private val reads = mutableListOf<Pair<Int, String>>()
    private val trail = TutorLessons.all.first { it.tutorId == Roster.all.first().id }
    private val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }

    private suspend fun facade() = TrainingFacade(
        board = MockChessnutBoard(), random = Random(7),
        lessonPacks = { floor ->
            synchronized(reads) { reads += floor to Thread.currentThread().name }
            File(dir + "floor-${floor.toString().padStart(2, '0')}.tsv").takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }
                ?.let { main -> File(dir + "floor-${floor.toString().padStart(2, '0')}-built.tsv").takeIf { it.exists() }?.let { b -> LessonPack.parse(b.readText())?.let { main + it } } ?: main }
        },
    ).also { it.initialize(); it.onDevShake(); it.confirmDevMode() }

    @Test fun thePackIsReadOffTheCallingThread() = runBlocking {
        val facade = facade()
        assertTrue(withContext(main) { facade.startTrailPuzzle(stop, trail) })
        assertTrue(reads.isNotEmpty(), "the stop's pack was never read")
        assertTrue(reads.none { it.second.startsWith("fake-main") }, "the pack was parsed on $reads")
    }

    @Test fun nextPositionsDoNotParseThePackAgain() = runBlocking {
        val facade = facade()
        withContext(main) { facade.startTrailPuzzle(stop, trail); facade.endPuzzle() }
        val afterFirst = reads.size
        repeat(4) { withContext(main) { assertTrue(facade.startTrailPuzzle(stop, trail)); facade.endPuzzle() } }
        assertEquals(afterFirst, reads.size, "the pack was read again on the next positions: $reads")
    }
}

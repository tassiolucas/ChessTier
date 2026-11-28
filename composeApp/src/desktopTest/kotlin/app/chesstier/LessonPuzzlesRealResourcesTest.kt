package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** #353: the lesson puzzle stops deliver their positions from the resources the APK packages, not from test fixtures. */
class LessonPuzzlesRealResourcesTest {
    private fun facade() = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::readLessonPack,
    )

    @Test fun sarahFirstLessonOpensForAFreshPlayer() = runBlocking {
        val facade = facade().also { it.initialize(); it.completeFirstSteps() }
        val trail = TutorLessons.SARAH
        val stop = trail.lessons.first()
        assertTrue(facade.startTrailPuzzle(stop, trail), "Sarah lesson 1 must open without Dev Mode once Primeiros passos is done")
    }

    @Test fun everyPuzzleLessonOfEveryTutorDeliversItsPositions() = runBlocking {
        val failures = mutableListOf<String>()
        for (trail in TutorLessons.all.filter { it.lessons.isNotEmpty() }) {
            val facade = facade().also { it.initialize(); it.onDevShake(); it.confirmDevMode() }
            for (stop in trail.lessons) {
                val kind = stop.kind as? LessonFormat.Puzzles ?: continue
                val ids = HashSet<String>()
                repeat(kind.positions) {
                    if (facade.startTrailPuzzle(stop, trail)) ids += facade.puzzleRun.value!!.puzzleId
                    facade.endPuzzle()
                }
                if (ids.size < kind.positions) failures += "${trail.tutorId}#${stop.number} ${stop.name}: ${ids.size}/${kind.positions}"
            }
        }
        assertTrue(failures.isEmpty(), "lessons short of positions: $failures")
    }
}

/** #536: the lessons of a floor open on different positions of their own theme. */
class LessonDistinctPositionsTest {
    // Parsing a pack replays every move of every row: do it once per floor, not once per puzzle started.
    private val packs = HashMap<Int, app.chesstier.puzzle.LessonPack?>()
    private suspend fun pack(floor: Int) = if (floor in packs) packs[floor] else readLessonPack(floor).also { packs[floor] = it }

    private fun facade() = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::pack,
    )

    @Test fun lessonsOfAFloorNeverShareAPositionAndMatchTheirTheme() = runBlocking {
        val failures = mutableListOf<String>()
        for (trail in TutorLessons.all.filter { it.lessons.isNotEmpty() }) {
            val facade = facade().also { it.initialize(); it.onDevShake(); it.confirmDevMode() }
            val owner = HashMap<String, Int>()
            val pack = pack(app.chesstier.journey.Roster.all.first { it.id == trail.tutorId }.floor)
            for (stop in trail.lessons) {
                val kind = stop.kind as? LessonFormat.Puzzles ?: continue
                repeat(kind.positions) {
                    if (!facade.startTrailPuzzle(stop, trail)) return@repeat
                    val id = facade.puzzleRun.value!!.puzzleId
                    owner[id]?.let { failures += "${trail.tutorId}: $id in lessons $it and ${stop.number}" }
                    owner[id] = stop.number
                    val themes = pack?.positions?.firstOrNull { it.id == id }?.themes.orEmpty()
                    val wanted = kind.theme.lichess
                    if (wanted.isNotEmpty() && themes.none { it in wanted }) failures += "${trail.tutorId}#${stop.number}: $id has $themes, wanted $wanted"
                    facade.endPuzzle()
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.take(15).toString())
    }
}

/** #625: the 15 stops of Sarah's trail open, one by one: puzzle stops deliver a position, match stops start a game. */
class SarahFifteenLessonsOpenTest {
    private fun facade() = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::readLessonPack,
    )

    @Test fun everyStopOfSarahOpens() = runBlocking {
        val trail = TutorLessons.SARAH
        assertTrue(trail.lessons.size == 15)
        val failures = mutableListOf<String>()
        for (stop in trail.lessons) {
            val facade = facade().also { it.initialize(); it.onDevShake(); it.confirmDevMode() } // dev mode: the trail unlocks in sequence
            when (stop.kind) {
                is LessonFormat.Puzzles -> {
                    if (!facade.startTrailPuzzle(stop, trail)) failures += "#${stop.number} ${stop.name}: no puzzle"
                }
                else -> {
                    facade.beginTrailMatch(stop, trail)
                    facade.startMarkedGame(null)
                    if (!facade.gameActive.value) failures += "#${stop.number} ${stop.name}: game did not start"
                    else if (facade.fen.value.isNullOrBlank()) failures += "#${stop.number} ${stop.name}: no position"
                    facade.resign()
                }
            }
        }
        assertTrue(failures.isEmpty(), "stops that did not open: $failures")
    }
}

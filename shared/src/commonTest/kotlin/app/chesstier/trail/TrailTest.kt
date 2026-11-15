package app.chesstier.trail

import app.chesstier.chess.ChessGame
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrailTest {
    private val trail = Trail.SARAH
    private val puzzleStops get() = trail.stops.filter { it.kind is StopKind.Puzzles }

    private fun finish(from: TrailProgress, until: Int): TrailProgress {
        var p = from
        while (p.completed < until) {
            val stop = assertNotNull(p.currentStop(trail))
            p = when (val k = stop.kind) {
                is StopKind.Puzzles -> generateSequence(p) { assertNotNull(it.solvePosition(trail)) }.drop(k.positions).first()
                else -> assertNotNull(p.completeStop(trail))
            }
        }
        return p
    }

    @Test fun trailHasFifteenStopsInFixedOrder() {
        assertEquals(15, trail.stops.size)
        assertEquals((1..15).toList(), trail.stops.map { it.number })
    }

    @Test fun compositionIsEightPuzzlesFourShortGamesThreeFullGames() {
        assertEquals(8, puzzleStops.size)
        assertEquals(4, trail.stops.count { it.kind is StopKind.ShortGame })
        assertEquals(3, trail.stops.count { it.kind is StopKind.FullGame })
    }

    @Test fun designLevelsAndPuzzleSizesMatchBoard2i() {
        assertEquals(List(5) { StopLevel.EASY } + List(5) { StopLevel.MEDIUM } + List(5) { StopLevel.HARD }, trail.stops.map { it.level })
        assertEquals(listOf(12, 15, 10, 12, 15, 12, 14, 13), puzzleStops.map { (it.kind as StopKind.Puzzles).positions })
        assertEquals(listOf(7, 11, 15), trail.stops.filter { it.kind is StopKind.FullGame }.map { it.number })
        assertEquals(listOf(3, 5, 9, 12), trail.stops.filter { it.kind is StopKind.ShortGame }.map { it.number })
    }

    @Test fun shortGamesStartFromValidMiddlegamePositions() {
        trail.stops.map { it.kind }.filterIsInstance<StopKind.ShortGame>().forEach {
            assertNotNull(runCatching { ChessGame.fromFen(it.startFen) }.getOrNull(), it.startFen)
            assertTrue(it.startFen.split(' ')[0] != "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR")
        }
    }

    @Test fun newProgressStartsAtStopOneWithTheRestLocked() {
        val p = TrailProgress()
        assertEquals(1, p.currentStop(trail)?.number)
        assertEquals(StopState.CURRENT, p.stateOf(trail, 1))
        assertEquals(StopState.LOCKED, p.stateOf(trail, 2))
        assertEquals(StopState.LOCKED, p.stateOf(trail, 15))
        assertEquals(false, p.bossUnlocked(trail))
    }

    @Test fun puzzleStopCompletesOnlyAfterAllItsPositions() {
        val n = (trail.stops[0].kind as StopKind.Puzzles).positions
        var p = TrailProgress()
        repeat(n - 1) { p = assertNotNull(p.solvePosition(trail)) }
        assertEquals(0, p.completed)
        assertEquals(n - 1, p.positionsSolved)
        p = assertNotNull(p.solvePosition(trail))
        assertEquals(1, p.completed)
        assertEquals(0, p.positionsSolved)
        assertEquals(StopState.DONE, p.stateOf(trail, 1))
        assertEquals(StopState.CURRENT, p.stateOf(trail, 2))
    }

    @Test fun gameStopRejectsPuzzleMovesAndPuzzleStopRejectsGameCompletion() {
        assertNull(TrailProgress().completeStop(trail))
        assertNull(TrailProgress(completed = 2).solvePosition(trail))
        assertNotNull(TrailProgress(completed = 2).completeStop(trail))
    }

    @Test fun bossOpensOnlyAfterAllFifteen() {
        assertEquals(false, finish(TrailProgress(), 14).bossUnlocked(trail))
        val done = finish(TrailProgress(), 15)
        assertEquals(true, done.bossUnlocked(trail))
        assertNull(done.currentStop(trail))
        assertNull(done.solvePosition(trail))
        assertNull(done.completeStop(trail))
    }

    @Test fun invalidProgressCannotBeBuilt() {
        listOf({ TrailProgress(completed = 16) }, { TrailProgress(completed = -1) }, { TrailProgress(positionsSolved = -1) }, { TrailProgress(completed = 15, positionsSolved = 1) })
            .forEach { build -> assertTrue(runCatching { build() }.isFailure) }
    }

    @Test fun puzzleStopUsesBankThemeAndSkipsThemesWithoutBankConcept() {
        val mate = trail.stops.first { (it.kind as? StopKind.Puzzles)?.theme == TrailTheme.MATE_IN_ONE }
        assertEquals(app.chesstier.insight.Concept.CHECKMATE, (mate.kind as StopKind.Puzzles).theme.concept)
        assertNull(TrailTheme.KNIGHT_MOVES.concept)
    }

    @Test fun progressIsSavedAndReloaded() = runTest {
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).saveTrail(finish(TrailProgress(), 5).solvePosition(trail)!!)
        val reloaded = LocalProgressRepository(store).getTrail()
        assertEquals(TrailProgress(completed = 5, positionsSolved = 1), reloaded)
    }

    @Test fun savedDataWithoutTrailLoadsAtTheStart() = runTest {
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).saveProfile(PlayerProfile(name = "Ana", estimatedRating = 900))
        val repo = LocalProgressRepository(store)
        assertEquals(TrailProgress(), repo.getTrail())
        assertEquals(900, repo.getProfile().estimatedRating)
    }

    @Test fun corruptedTrailDataFallsBackToTheStart() = runTest {
        val store = InMemoryKeyValueStore()
        store.putString("trail.v1", """{"completed":99}""")
        assertEquals(TrailProgress(), LocalProgressRepository(store).getTrail())
    }

    @Test fun completingStopsDoesNotChangeTheRating() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        val profile = PlayerProfile(estimatedRating = 777, gamesPlayed = 3)
        repo.saveProfile(profile)
        repo.saveTrail(finish(TrailProgress(), 15))
        assertEquals(profile, repo.getProfile())
    }
}

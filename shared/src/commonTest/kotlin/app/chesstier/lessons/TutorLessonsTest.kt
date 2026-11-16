package app.chesstier.lessons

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

class TutorLessonsTest {
    private val trail = TutorLessons.SARAH
    private val puzzleStops get() = trail.lessons.filter { it.kind is LessonFormat.Puzzles }

    private fun finish(from: LessonProgress, until: Int): LessonProgress {
        var p = from
        while (p.completed < until) {
            val stop = assertNotNull(p.currentStop(trail))
            p = when (val k = stop.kind) {
                is LessonFormat.Puzzles -> generateSequence(p) { assertNotNull(it.solvePosition(trail)) }.drop(k.positions).first()
                else -> assertNotNull(p.completeStop(trail))
            }
        }
        return p
    }

    @Test fun trailHasFifteenStopsInFixedOrder() {
        assertEquals(15, trail.lessons.size)
        assertEquals((1..15).toList(), trail.lessons.map { it.number })
    }

    @Test fun compositionIsEightPuzzlesFourShortGamesThreeFullGames() {
        assertEquals(8, puzzleStops.size)
        assertEquals(4, trail.lessons.count { it.kind is LessonFormat.ShortGame })
        assertEquals(3, trail.lessons.count { it.kind is LessonFormat.FullGame })
    }

    @Test fun designLevelsAndPuzzleSizesMatchBoard2i() {
        assertEquals(List(5) { LessonLevel.EASY } + List(5) { LessonLevel.MEDIUM } + List(5) { LessonLevel.HARD }, trail.lessons.map { it.level })
        assertEquals(listOf(12, 15, 10, 12, 15, 12, 14, 13), puzzleStops.map { (it.kind as LessonFormat.Puzzles).positions })
        assertEquals(listOf(13, 14, 15), trail.lessons.filter { it.kind is LessonFormat.FullGame }.map { it.number })
        assertEquals(listOf(9, 10, 11, 12), trail.lessons.filter { it.kind is LessonFormat.ShortGame }.map { it.number })
    }

    @Test fun lessonTitlesAndThemesFollowTheFloorOneCurriculum() {
        assertEquals(
            listOf(
                "Como andam torre, bispo e dama", "Como andam cavalo, rei e peão", "Pegue a peça sem defesa", "Proteja sua peça",
                "Saia do xeque", "Mate em 1 com a dama", "Mate na última fileira", "O peão vira dama", "Quanto vale cada peça",
                "Roque: o rei em segurança", "Cuidado com o afogado", "Mate com dama e rei", "Abrir o jogo: centro e peças para fora",
                "Caça às peças soltas", "Termine com mate",
            ),
            trail.lessons.map { it.name },
        )
        assertEquals(
            listOf("PIECE_LINES", "KNIGHT_MOVES", "LOOSE_PIECE", "PROTECT_PIECE", "ESCAPE_CHECK", "MATE_IN_ONE", "BACK_RANK_MATE", "PROMOTION"),
            puzzleStops.map { (it.kind as LessonFormat.Puzzles).theme.name },
        )
    }

    private fun startOf(number: Int) = ChessGame.fromFen((trail.lessons[number - 1].kind as LessonFormat.ShortGame).startFen)

    @Test fun castlingLessonStartsWithCastlingAvailable() {
        assertTrue(startOf(10).legalMoves().any { it.uci() == "e1g1" })
    }

    @Test fun stalemateLessonIsQueenAndKingAgainstKingWithoutBeingOver() {
        val g = startOf(11)
        assertEquals("KQk", g.placement.filter { it.isLetter() }.toList().sortedBy { "KQk".indexOf(it) }.joinToString(""))
        assertTrue(!g.isCheckmate() && !g.isStalemate() && g.legalMoves().isNotEmpty())
    }

    @Test fun queenMateLessonIsQueenAndKingAgainstKingWithMatingMaterial() {
        val g = startOf(12)
        assertEquals(3, g.placement.count { it.isLetter() })
        assertTrue(g.hasMatingMaterial(true) && !g.inCheck() && !g.isStalemate())
    }

    @Test fun shortGamesStartFromValidMiddlegamePositions() {
        trail.lessons.map { it.kind }.filterIsInstance<LessonFormat.ShortGame>().forEach {
            assertNotNull(runCatching { ChessGame.fromFen(it.startFen) }.getOrNull(), it.startFen)
            assertTrue(it.startFen.split(' ')[0] != "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR")
        }
    }

    @Test fun newProgressStartsAtStopOneWithTheRestLocked() {
        val p = LessonProgress()
        assertEquals(1, p.currentStop(trail)?.number)
        assertEquals(LessonState.CURRENT, p.stateOf(trail, 1))
        assertEquals(LessonState.LOCKED, p.stateOf(trail, 2))
        assertEquals(LessonState.LOCKED, p.stateOf(trail, 15))
        assertEquals(false, p.examUnlocked(trail))
    }

    @Test fun puzzleStopCompletesOnlyAfterAllItsPositions() {
        val n = (trail.lessons[0].kind as LessonFormat.Puzzles).positions
        var p = LessonProgress()
        repeat(n - 1) { p = assertNotNull(p.solvePosition(trail)) }
        assertEquals(0, p.completed)
        assertEquals(n - 1, p.positionsSolved)
        p = assertNotNull(p.solvePosition(trail))
        assertEquals(1, p.completed)
        assertEquals(0, p.positionsSolved)
        assertEquals(LessonState.DONE, p.stateOf(trail, 1))
        assertEquals(LessonState.CURRENT, p.stateOf(trail, 2))
    }

    @Test fun gameStopRejectsPuzzleMovesAndPuzzleStopRejectsGameCompletion() {
        assertNull(LessonProgress().completeStop(trail))
        assertNull(LessonProgress(completed = 8).solvePosition(trail))
        assertNotNull(LessonProgress(completed = 8).completeStop(trail))
    }

    @Test fun bossOpensOnlyAfterAllFifteen() {
        assertEquals(false, finish(LessonProgress(), 14).examUnlocked(trail))
        val done = finish(LessonProgress(), 15)
        assertEquals(true, done.examUnlocked(trail))
        assertNull(done.currentStop(trail))
        assertNull(done.solvePosition(trail))
        assertNull(done.completeStop(trail))
    }

    @Test fun invalidProgressCannotBeBuilt() {
        listOf({ LessonProgress(completed = 16) }, { LessonProgress(completed = -1) }, { LessonProgress(positionsSolved = -1) }, { LessonProgress(completed = 15, positionsSolved = 1) })
            .forEach { build -> assertTrue(runCatching { build() }.isFailure) }
    }

    @Test fun puzzleStopUsesBankThemeAndSkipsThemesWithoutBankConcept() {
        val mate = trail.lessons.first { (it.kind as? LessonFormat.Puzzles)?.theme == LessonTheme.MATE_IN_ONE }
        assertEquals(app.chesstier.insight.Concept.CHECKMATE, (mate.kind as LessonFormat.Puzzles).theme.concept)
        assertNull(LessonTheme.KNIGHT_MOVES.concept)
    }

    @Test fun progressIsSavedAndReloaded() = runTest {
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).saveLessonProgress("sarah", finish(LessonProgress(), 5).solvePosition(trail)!!)
        val reloaded = LocalProgressRepository(store).getLessonProgress("sarah")
        assertEquals(LessonProgress(completed = 5, positionsSolved = 1), reloaded)
    }

    @Test fun savedDataWithoutTrailLoadsAtTheStart() = runTest {
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).saveProfile(PlayerProfile(name = "Ana", estimatedRating = 900))
        val repo = LocalProgressRepository(store)
        assertEquals(LessonProgress(), repo.getLessonProgress("sarah"))
        assertEquals(900, repo.getProfile().estimatedRating)
    }

    @Test fun corruptedTrailDataFallsBackToTheStart() = runTest {
        val store = InMemoryKeyValueStore()
        store.putString("trail.v1", """{"completed":99}""")
        assertEquals(LessonProgress(), LocalProgressRepository(store).getLessonProgress("sarah"))
    }

    @Test fun completingStopsDoesNotChangeTheRating() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        val profile = PlayerProfile(estimatedRating = 777, gamesPlayed = 3)
        repo.saveProfile(profile)
        repo.saveLessonProgress("sarah", finish(LessonProgress(), 15))
        assertEquals(profile, repo.getProfile())
    }
}

class TutorsRosterTest {
    @Test
    fun twelveTutorsAndOnlyFloorsOneTwoAndNineToTwelveHaveLessons() {
        assertEquals(12, TutorLessons.all.size)
        assertEquals(app.chesstier.journey.Roster.all.map { it.id }, TutorLessons.all.map { it.tutorId })
        assertEquals(TutorLessons.STOPS, TutorLessons.all.first().lessons.size)
        assertEquals(TutorLessons.STOPS, TutorLessons.all[1].lessons.size)
        val withLessons = setOf(1, 2, 6, 7, 8, 9, 10, 11, 12)
        TutorLessons.all.forEachIndexed { i, t ->
            assertEquals((i + 1) in withLessons, t.lessons.isNotEmpty(), "floor ${i + 1}")
        }
    }
}

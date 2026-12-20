package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FEN = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"

/** AC-AUL-45, AC-TRE-26, AC-TRE-27 (#963): estrelas, combo e lance brilhante no fluxo real da lição de puzzles. */
class LessonStarsFacadeTest {
    private val tutor = TutorLessons.SARAH
    private val stop = tutor.lessons[7]
    private val positions = (stop.kind as LessonFormat.Puzzles).positions

    private fun bank(rating: Int = 800) = PuzzleBank((1..20).map { Puzzle("m$it", FEN, listOf("a1a8"), rating, setOf(Concept.CHECKMATE)) })

    private suspend fun facade(store: InMemoryKeyValueStore = InMemoryKeyValueStore(), rating: Int = 800): TrainingFacade {
        val repo = LocalProgressRepository(store)
        repo.saveLessonProgress("sarah", LessonProgress(7, firstSteps = true))
        return TrainingFacade(board = MockChessnutBoard(), progress = repo, random = Random(1), lessonPacks = { bank(rating).asSarahPack() })
            .also { it.initialize() }
    }

    private suspend fun TrainingFacade.playAll(mistakeAt: Int? = null, hintAt: Int? = null) {
        repeat(positions) { i ->
            assertTrue(startTrailPuzzle(stop, tutor))
            if (i == mistakeAt) puzzleMove("b2b3")
            if (i == hintAt) puzzleHint()
            puzzleMove("a1a8")
        }
    }

    @Test fun cleanRunIsThreeStarsAndSaved() = runTest {
        val store = InMemoryKeyValueStore()
        val f = facade(store)
        f.playAll()
        assertEquals(3, f.lessonCompletion.value!!.stars)
        assertEquals(3, f.stars.value.of("sarah", stop.number))
        assertEquals(3, LocalProgressRepository(store).getStars().of("sarah", stop.number), "persistido junto do progresso")
    }

    @Test fun aMistakeMakesItTwoStars() = runTest {
        val f = facade(); f.playAll(mistakeAt = 3)
        assertEquals(2, f.lessonCompletion.value!!.stars)
    }

    @Test fun aHintMakesItOneStar() = runTest {
        val f = facade(); f.playAll(hintAt = 5)
        assertEquals(1, f.lessonCompletion.value!!.stars)
    }

    @Test fun comboClimbsAndBreaksOnAMistake() = runTest {
        val f = facade()
        assertTrue(f.startTrailPuzzle(stop, tutor)); f.puzzleMove("a1a8")
        assertEquals(1, f.combo.value.streak)
        assertTrue(f.startTrailPuzzle(stop, tutor)); f.puzzleMove("a1a8")
        assertEquals("x2", f.combo.value.label)
        assertTrue(f.startTrailPuzzle(stop, tutor)); f.puzzleMove("b2b3")
        assertEquals(0, f.combo.value.streak)
        assertEquals(2, f.combo.value.best)
    }

    @Test fun brilliantOnlyOnAHardPositionAtTheFirstTry() = runTest {
        val easy = facade(rating = 800)
        assertTrue(easy.startTrailPuzzle(stop, tutor)); easy.puzzleMove("a1a8")
        assertNull(easy.brilliant.value)

        val hard = facade(rating = 2200)
        assertTrue(hard.startTrailPuzzle(stop, tutor)); hard.puzzleMove("b2b3"); hard.puzzleMove("a1a8")
        assertNull(hard.brilliant.value, "errou antes: não é brilhante")

        val clean = facade(rating = 2200)
        assertTrue(clean.startTrailPuzzle(stop, tutor)); clean.puzzleMove("a1a8")
        assertNotNull(clean.brilliant.value)
        assertFalse(clean.brilliant.value!!.square.isEmpty())
    }

    private suspend fun TrainingFacade.redoAll(hint: Boolean) {
        repeat(positions) { i ->
            assertTrue(startLessonRedo(stop, tutor, restart = i == 0))
            if (hint && i == 0) puzzleHint()
            puzzleMove("a1a8")
            endPuzzle()
        }
    }

    @Test fun redoRaisesTheBestButNeverLowersIt() = runTest {
        val f = facade(); f.playAll(hintAt = 0)
        assertEquals(1, f.stars.value.of("sarah", stop.number))
        f.redoAll(hint = false)
        assertEquals(3, f.stars.value.of("sarah", stop.number))
        f.redoAll(hint = true)
        assertEquals(3, f.stars.value.of("sarah", stop.number), "refazer pior não diminui")
    }

    /** AC-TRE-24: refazer lição concluída só paga a melhora de estrelas (5 por estrela a mais), nunca lance certo (anti-farm). */
    @Test fun `AC-TRE-24 redo pays only the star difference and no move xp`() = runTest {
        val f = facade(); f.playAll(hintAt = 0)
        assertEquals(1, f.stars.value.of("sarah", stop.number))
        val before = f.xp.total.value
        f.redoAll(hint = false) // 1 -> 3 estrelas: +2 estrelas = 10 XP, nenhum lance certo
        assertEquals(before + 10L, f.xp.total.value)
        f.redoAll(hint = false) // mesma nota: nada
        assertEquals(before + 10L, f.xp.total.value, "refazer sem melhorar não paga (sem farm)")
        f.redoAll(hint = true) // pior: nada
        assertEquals(before + 10L, f.xp.total.value)
    }

    @Test fun floorTotalSumsLessons() = runTest {
        val f = facade(); f.playAll()
        assertEquals(3, f.stars.value.total("sarah"))
    }
}

package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.insight.Concept
import app.chesstier.journey.Roster
import app.chesstier.lesson.Lesson
import app.chesstier.lesson.LessonStep
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.platform.TimeSource
import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleBank
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** #569: mistakes of lessons and puzzles reach the log, and the Treino livre walks the spaced queue over several days. */
class MistakeReviewFacadeTest {
    private val day = 86_400_000L
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
    private var now = 100 * day
    private val store = InMemoryKeyValueStore()
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"
    private fun pack(floor: Int): LessonPack? =
        File(dir + "floor-${floor.toString().padStart(2, '0')}.tsv").takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }
            ?.let { main -> File(dir + "floor-${floor.toString().padStart(2, '0')}-built.tsv").takeIf { it.exists() }?.let { b -> LessonPack.parse(b.readText())?.let { main + it } } ?: main }

    private val askLesson = Lesson("t1", "O mate do pastor", listOf(LessonStep.Ask(scholar, "Qual lance?", setOf(Move.fromUci("h5f7")!!), listOf("Olhe f7"), "Isso")))

    private suspend fun newFacade() = TrainingFacade(
        board = MockChessnutBoard(), random = Random(7), boardStore = store, time = TimeSource { now },
        lessonPacks = { pack(it) }, lessons = { if (it == "t1") askLesson else null },
        puzzleBank = PuzzleBank(listOf(Puzzle("p1", scholar, listOf("h5f7"), 1000, setOf(Concept.CHECKMATE)))),
    ).also { it.initialize(); it.onDevShake(); it.confirmDevMode() }

    private fun wrongMove(fen: String, right: String): String =
        ChessGame.fromFen(fen).legalMoves().map { it.uci() }.first { it != right && !ChessGame.fromFen(fen).copy().also { g -> g.applyMove(Move.fromUci(it)!!) }.isCheckmate() }

    @Test fun `a wrong answer in a lesson step is filed with the lesson as origin`() = runBlocking {
        val facade = newFacade()
        assertTrue(facade.startLesson("t1"))
        facade.lessonMove(wrongMove(scholar, "h5f7"))
        val entry = facade.mistakes.value.entries.single()
        assertEquals(MistakeOrigin.LESSON, entry.origin)
        assertEquals("h5f7", entry.bestUci)
        assertEquals(scholar, entry.fen)
        assertEquals("O mate do pastor", entry.source)
        assertEquals("Mate em 1", entry.theme) // AC-TRE-16: the tactic, not the lesson title
    }

    @Test fun `a right answer in a lesson step files nothing`() = runBlocking {
        val facade = newFacade()
        facade.startLesson("t1")
        facade.lessonMove("h5f7")
        assertTrue(facade.mistakes.value.entries.isEmpty())
    }

    @Test fun `a wrong move on a lesson stop puzzle is filed as a lesson mistake with the tutor and theme`() = runBlocking {
        val facade = newFacade()
        val tutor = Roster.all.first()
        val trail = TutorLessons.all.first { it.tutorId == tutor.id }
        val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }
        assertTrue(facade.startTrailPuzzle(stop, trail))
        val run = assertNotNull(facade.puzzleRun.value)
        val right = assertNotNull(pack(tutor.floor)).positions.first { it.id == run.puzzleId }.solution.first()
        assertEquals(PuzzleAttempt.Wrong, facade.puzzleMove(wrongMove(run.fen, right)))
        val entry = facade.mistakes.value.entries.single()
        assertEquals(MistakeOrigin.LESSON, entry.origin)
        assertEquals(right, entry.bestUci)
        assertTrue(trail.tutorName in entry.source && stop.name in entry.source, entry.source)
        assertTrue(entry.theme != stop.name && entry.theme.isNotBlank(), "AC-TRE-16: theme was the lesson title: ${entry.theme}")
    }

    @Test fun `a wrong move on a loose puzzle is filed as a puzzle mistake with its tactic`() = runBlocking {
        val facade = newFacade()
        assertTrue(facade.startPuzzle(Concept.CHECKMATE))
        facade.puzzleMove(wrongMove(scholar, "h5f7"))
        val entry = facade.mistakes.value.entries.single()
        assertEquals(MistakeOrigin.PUZZLE, entry.origin)
        assertEquals("Mate em 1", entry.theme) // AC-TRE-16: the motive on the position, not the concept name
    }

    @Test fun `AC-TRE-16 a wrong move on a puzzle files the tactical theme from the puzzle's own Lichess tags`() = runBlocking {
        val tagged = Puzzle("p2", scholar, listOf("h5f7"), 1000, setOf(Concept.CHECKMATE), themes = listOf("mate", "mateIn1", "oneMove", "opening"))
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(7), boardStore = InMemoryKeyValueStore(), time = TimeSource { now },
            puzzleBank = PuzzleBank(listOf(tagged)),
        ).also { it.initialize(); it.onDevShake(); it.confirmDevMode() }
        assertTrue(facade.startPuzzle(Concept.CHECKMATE))
        facade.puzzleMove(wrongMove(scholar, "h5f7"))
        assertEquals("Mate em 1", facade.mistakes.value.entries.single().theme)
    }

    @Test fun `the log survives a restart`() = runBlocking {
        val first = newFacade()
        first.startPuzzle(Concept.CHECKMATE)
        first.puzzleMove(wrongMove(scholar, "h5f7"))
        val again = newFacade()
        assertEquals(first.mistakes.value.entries, again.mistakes.value.entries)
    }

    @Test fun `without mistakes there is nothing to review`() = runBlocking {
        assertFalse(newFacade().startMistakeReview())
    }

    @Test fun `the review shows the mistake, and two right answers on different days master it`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.GAME, scholar, "h5f7", "Sarah", "Erro na partida")
        assertTrue(facade.startMistakeReview())
        assertEquals(scholar, facade.puzzleRun.value!!.fen)
        assertEquals("Sarah", facade.reviewedMistake()!!.source)
        facade.puzzleMove("h5f7") // same day as the miss: does not count, waits for tomorrow
        facade.endPuzzle()
        assertFalse(facade.startMistakeReview(), "nothing left today")
        now += day
        assertTrue(facade.startMistakeReview()); facade.puzzleMove("h5f7"); facade.endPuzzle()
        assertEquals(1, facade.mistakes.value.entries.single().correctDays.size)
        assertFalse(facade.startMistakeReview(), "after a right answer it waits for another day")
        now += day
        assertTrue(facade.startMistakeReview()); facade.puzzleMove("h5f7"); facade.endPuzzle()
        assertTrue(facade.mistakes.value.entries.single().mastered)
        assertFalse(facade.startMistakeReview())
    }

    private val startFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    @Test fun `AC-TRE-16 the review of a theme opens only positions of that theme`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, startFen, "e2e4", "", "Cravada")
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Garfo")
        assertTrue(facade.startMistakeReview(theme = "garfo"))
        assertEquals("Garfo", facade.reviewedMistake()!!.theme)
        assertEquals(scholar, facade.puzzleRun.value!!.fen)
        facade.endPuzzle()
        assertTrue(facade.startMistakeReview(theme = "Cravada"))
        assertEquals("Cravada", facade.reviewedMistake()!!.theme)
    }

    @Test fun `AC-TRE-16 a theme with nothing due today does not open, while the other themes still do`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Garfo")
        assertFalse(facade.startMistakeReview(theme = "Cravada"))
        assertTrue(facade.startMistakeReview())
    }

    @Test fun `AC-TRE-16 the facade lists the themes of the pending mistakes with what is due`() = runBlocking {
        val facade = newFacade()
        assertTrue(facade.mistakeThemes().isEmpty())
        facade.reportMistake(MistakeOrigin.PUZZLE, startFen, "e2e4", "", "Cravada")
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Garfo")
        facade.reportMistake(MistakeOrigin.PUZZLE, startFen, "d2d4", "", "garfo")
        assertEquals(listOf("Garfo" to 2, "Cravada" to 1), facade.mistakeThemes().map { it.theme to it.due })
    }

    @Test fun `two wrong tries in the review count one miss and the puzzle rating stays`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Mate")
        val ratingBefore = facade.puzzleTraining.value.rating
        assertTrue(facade.startMistakeReview())
        facade.puzzleMove("a2a3"); facade.puzzleMove("b2b3")
        facade.endPuzzle()
        assertEquals(2, facade.mistakes.value.entries.single().misses)
        assertEquals(ratingBefore, facade.puzzleTraining.value.rating)
        assertTrue(facade.puzzleTraining.value.solved.isEmpty())
    }

    @Test fun `a wrong answer on a later day wipes the right answers so far`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Mate")
        now += day
        facade.startMistakeReview(); facade.puzzleMove("h5f7"); facade.endPuzzle()
        now += 3 * day
        facade.startMistakeReview(); facade.puzzleMove("a2a3"); facade.endPuzzle()
        val entry = facade.mistakes.value.entries.single()
        assertEquals(emptyList(), entry.correctDays)
        assertEquals(3, entry.required, "a repeated mistake now needs three days")
    }

    /**
     * AC-TRE-16: Voltar, then another theme. The position of the first theme may still be open (its cleanup is async and can be lost),
     * and opening the second theme must not hand that one back.
     */
    @Test fun `AC-TRE-16 opening another theme replaces a position left open by the previous one`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, startFen, "e2e4", "", "Cravada")
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Garfo")
        assertTrue(facade.openMistakeReview("Garfo"))
        assertEquals("Garfo", facade.reviewedMistake()!!.theme)
        // no endPuzzle(): the screen left the theme without its cleanup having run
        assertTrue(facade.openMistakeReview("Cravada"))
        assertEquals("Cravada", facade.reviewedMistake()!!.theme)
        assertEquals(startFen, facade.puzzleRun.value!!.fen)
    }

    @Test fun `AC-TRE-16 reopening the same theme keeps the open position (rotation)`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Garfo")
        assertTrue(facade.openMistakeReview("garfo"))
        facade.puzzleMove("a2a3")
        assertTrue(facade.openMistakeReview("Garfo"))
        assertEquals(1, facade.puzzleRun.value!!.mistakes, "the position in progress is kept")
    }

    /** AC-TRE-16: a game in progress no longer blocks the review; the game stays open (saved) underneath. */
    @Test fun `AC-TRE-16 the review opens with a free game open and the game stays`() = runBlocking {
        val facade = newFacade()
        facade.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Garfo")
        facade.startGame(app.chesstier.game.PlayerColor.WHITE)
        assertTrue(facade.gameActive.value)
        assertTrue(facade.openMistakeReview("Garfo"))
        assertEquals(scholar, facade.puzzleRun.value!!.fen)
        assertTrue(facade.gameActive.value, "the game is still there")
        assertTrue(facade.hasResumableGame())
        facade.endPuzzle()
        assertTrue(facade.gameActive.value)
    }
}

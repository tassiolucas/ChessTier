package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.PlayerColor
import app.chesstier.journey.CommonBoardSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import app.chesstier.openings.book.BookLine
import app.chesstier.openings.book.BookPlan
import app.chesstier.openings.book.LineKind
import app.chesstier.openings.book.OpeningBookTree
import kotlinx.coroutines.flow.first
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Jogar a partir daqui" (#303): FreeSetup -> beginFreeMatch -> startGame starts from the line's position, not the initial one. */
class PlayFromHereTest {
    private val afterE4E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2"

    private suspend fun facade() = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = TeachEngine("d8h4", "g8f6"),
        analyst = MaterialAnalysisEngine(), progress = LocalProgressRepository(InMemoryKeyValueStore()).also { it.markIntroVideoSeen("sarah") }, // AC-VOZ-16
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    @Test
    fun theGameStartsFromTheLinePosition() = runTest {
        val f = facade()
        f.beginFreeMatch(FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, null, afterE4E5))
        f.startMarkedGame(null)
        // Qh5 is only legal because 1.e4 e5 is already on the board.
        withContext(Dispatchers.Default) { withTimeout(15_000) { f.simulateUci("d1h5") } }
        assertEquals("Qh5", f.moves.value.first())
    }

    @Test
    fun withoutAFenTheGameStartsFromTheInitialPosition() = runTest {
        val f = facade()
        f.beginFreeMatch(FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO))
        f.startMarkedGame(null)
        withContext(Dispatchers.Default) { withTimeout(15_000) { f.simulateUci("d1h5") } }
        assertEquals(emptyList(), f.moves.value, "illegal from the initial position")
    }

    @Test
    fun withTheBookTheBotAnswersFromItAndTheGameStartsAtTheBeginning() = runTest {
        val f = facade()
        val tree = OpeningBookTree.build(listOf(BookLine(LineKind.CATALOG, "C20", "King's Pawn Game", listOf("e4", "e5", "Nf3")))).tree
        f.beginFreeMatch(FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, book = BookPlan(tree)))
        f.startMarkedGame(null)
        withContext(Dispatchers.Default) {
            withTimeout(15_000) { f.simulateUci("e2e4"); f.moves.first { it.size >= 2 } }
        }
        assertEquals(listOf("e4", "e5"), f.moves.value, "e5 is the book's answer; the engine would have played d8h4")
    }

    /** The coach feed after starting a free game of a tutor who has not introduced themself yet, with or without the book. */
    private suspend fun feedAfterStarting(book: BookPlan?): List<String> {
        val f = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = TeachEngine("d8h4"),
            analyst = MaterialAnalysisEngine(), progress = LocalProgressRepository(InMemoryKeyValueStore()).also { it.markIntroVideoSeen("sarah") }, // AC-VOZ-16
        )
        f.markIntroVideoSeen("sarah") // AC-VOZ-16: apresentada nas Lições (sem initialize, o estado vem daqui)
        f.setTeachMode(TeachMode.NEVER)
        f.beginFreeMatch(FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, book = book))
        f.startMarkedGame(null)
        return f.coachFeed.value
    }

    @Test
    fun theBookGameHasNoTutorGreeting() = runTest {
        val tree = OpeningBookTree.build(listOf(BookLine(LineKind.CATALOG, "C20", "King's Pawn Game", listOf("e4", "e5")))).tree
        assertEquals(false, feedAfterStarting(null).any { "Prazer em te conhecer" in it }, "AC-JOG-12: nem a partida livre comum tem saudação de tutor")
        assertEquals(false, feedAfterStarting(BookPlan(tree)).any { "Prazer em te conhecer" in it })
    }
}

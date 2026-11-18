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
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** "Jogar a partir daqui" (#303): FreeSetup -> beginFreeMatch -> startGame starts from the line's position, not the initial one. */
class PlayFromHereTest {
    private val afterE4E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2"

    private suspend fun facade() = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = TeachEngine("d8h4", "g8f6"),
        analyst = MaterialAnalysisEngine(), progress = LocalProgressRepository(InMemoryKeyValueStore()),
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
}

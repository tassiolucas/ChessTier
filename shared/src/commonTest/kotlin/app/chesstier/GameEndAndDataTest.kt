package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.LessonCoach
import app.chesstier.data.GameRecord
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.data.updateProfileAfterGame
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameLoop
import app.chesstier.game.PlayerColor
import app.chesstier.platform.isoTimestamp
import app.chesstier.platform.pgnDate
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class Scripted(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(queue.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class GameEndAndDataTest {
    @Test
    fun threefoldRepetitionEndsInDraw() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val loop = GameLoop(board, Scripted("g8f6", "f6g8", "g8f6", "f6g8"), PlayerColor.WHITE)
        var result: String? = null
        var reason: String? = null
        loop.onEvent { if (it.kind == "game_over") { result = it.detail["result"]; reason = it.detail["reason"] } }
        loop.start()
        for (uci in listOf("g1f3", "f3g1", "g1f3", "f3g1")) board.applyUciMove(uci)
        assertEquals("1/2-1/2", result)
        assertEquals("repetição tripla", reason)
    }

    @Test
    fun scholarsMateProducesValidPgn() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val loop = GameLoop(board, Scripted("e7e5", "b8c6", "g8f6"), PlayerColor.WHITE, opponentName = "Maia 1100")
        var pgn = ""
        loop.onEvent { if (it.kind == "game_over") pgn = it.detail["pgn"]!! }
        loop.start()
        for (uci in listOf("e2e4", "f1c4", "d1h5", "h5f7")) board.applyUciMove(uci)
        assertTrue(pgn.contains("[Result \"1-0\"]"), pgn)
        assertTrue(pgn.contains("[Black \"Maia 1100\"]"), pgn)
        assertTrue(pgn.trimEnd().endsWith("1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 4. Qxf7# 1-0"), pgn)
        // O coach consegue reler o PGN e reconhece o mate.
        val review = LessonCoach().postGameReview(pgn, "", "")
        assertTrue(review.contains("brancas ganharam"), review)
    }

    @Test
    fun simulatorCanPlayBlack() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val loop = GameLoop(board, Scripted("e2e4", "g1f3"), PlayerColor.BLACK)
        val sans = mutableListOf<String>()
        loop.onEvent { e -> e.detail["san"]?.let { sans += it } }
        loop.start()
        assertTrue(loop.canUserPlay("e7e5"))
        board.applyUciMove("e7e5")
        assertEquals(listOf("e4", "e5", "Nf3"), sans)
    }

    @Test
    fun progressSurvivesRestart() = runTest {
        val store = InMemoryKeyValueStore()
        val first = LocalProgressRepository(store)
        first.saveProfile(PlayerProfile(estimatedRating = 1400, engineElo = 1500))
        first.addGame(GameRecord(id = "1", result = "1-0", userColor = "white", engineElo = 1500))
        first.addCoachNote("post_game", "Boa partida")
        val second = LocalProgressRepository(store)
        assertEquals(1, second.recentGames().size)
        assertEquals(1, second.getProfile().gamesPlayed)
        assertEquals("Boa partida", second.recentNotes().first().second)
    }

    @Test
    fun eloUsesOpponentStrength() {
        val me = PlayerProfile(estimatedRating = 1200)
        val winVsStrong = updateProfileAfterGame(me, GameRecord(result = "1-0", userColor = "white", engineElo = 1600))
        val winVsWeak = updateProfileAfterGame(me, GameRecord(result = "1-0", userColor = "white", engineElo = 800))
        assertTrue(winVsStrong.estimatedRating - 1200 > winVsWeak.estimatedRating - 1200)
        val drawVsEqual = updateProfileAfterGame(me, GameRecord(result = "1/2-1/2", userColor = "black", engineElo = 1200))
        assertEquals(1200, drawVsEqual.estimatedRating)
        assertEquals(1, drawVsEqual.draws)
    }

    @Test
    fun dates() {
        assertEquals("2026.11.02", pgnDate(1_793_588_400_000L))
        assertEquals("1970-01-01T00:00:00Z", isoTimestamp(0))
        assertEquals("2024-02-29T12:34:56Z", isoTimestamp(1_709_210_096_000L))
    }

    @Test
    fun takeBackInSimulatorRestoresPosition() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val loop = GameLoop(board, Scripted("e7e5", "b8c6", "d7d5"), PlayerColor.WHITE)
        loop.start()
        board.applyUciMove("e2e4")
        board.applyUciMove("g1f3")
        assertTrue(loop.takeBack())
        assertEquals(listOf("e4", "e5"), loop.snapshot().movesSan)
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR", board.lastPlacement.value)
        board.applyUciMove("d2d4")
        assertEquals(listOf("e4", "e5", "d4", "d5"), loop.snapshot().movesSan)
    }
}

package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.ClockPolicy
import app.chesstier.game.GameLoop
import app.chesstier.game.PlayerColor
import app.chesstier.game.TimeControl
import app.chesstier.platform.TimeSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class Time(var now: Long = 0) : TimeSource {
    override fun nowMs() = now
}

private class NoEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** #653: o modo do relógio, o tempo de cada lado e a vez sobrevivem a fechar e reabrir o app. */
class ClockSessionRestoreTest {
    private val moves = listOf("e2e4", "e7e5")

    private fun save(repo: SessionRepository, control: TimeControl?, whiteMs: Long, blackMs: Long) = repo.save(
        ActiveGameSession(
            movesUci = moves,
            clockWhiteMs = whiteMs,
            clockBlackMs = blackMs,
            clockMode = ActiveGameSession.clockModeOf(control),
            clockInitialMs = control?.initialMs,
            clockIncrementMs = control?.incrementMs,
        ),
    )

    private suspend fun restore(session: ActiveGameSession, time: Time): GameLoop {
        // Jogo livre: sem opponentId, então o andar é desconhecido e o padrão antigo seria 10+0.
        val loop = GameLoop(
            MockChessnutBoard().also { it.connect() }, NoEngine(), PlayerColor.WHITE,
            timeControl = session.savedTimeControl { ClockPolicy.timeControlFor(null) }, timeSource = time,
        )
        assertTrue(loop.resume(session.movesUci, BoardOrientation.Normal, whiteMs = session.clockWhiteMs, blackMs = session.clockBlackMs))
        return loop
    }

    @Test
    fun risingClockContinuesFromSavedValueAndNeverFlags() = runTest {
        val repo = SessionRepository(InMemoryKeyValueStore())
        save(repo, null, whiteMs = 95_000, blackMs = 80_000)
        val session = repo.load()!!
        assertNull(session.savedTimeControl { TimeControl.DEFAULT })
        val time = Time()
        val loop = restore(session, time)
        assertNull(loop.timeControl)
        assertEquals(95_000, loop.remainingMs(PlayerColor.WHITE))
        time.now += 7_000 // só o tempo com o app aberto conta
        assertEquals(102_000, loop.remainingMs(PlayerColor.WHITE)) // vez das brancas (2 lances)
        assertEquals(80_000, loop.remainingMs(PlayerColor.BLACK))
        assertNull(loop.result)
    }

    @Test
    fun timedClockKeepsSavedTimeAndOnlyOpenTimeIsCharged() = runTest {
        val repo = SessionRepository(InMemoryKeyValueStore())
        val control = TimeControl(300_000, 2_000)
        save(repo, control, whiteMs = 200_000, blackMs = 150_000)
        val session = repo.load()!!
        assertEquals(control, session.savedTimeControl { TimeControl.DEFAULT })
        val time = Time(now = 1_000_000) // o relógio de parede avançou muito enquanto o app estava fechado
        val loop = restore(session, time)
        assertEquals(control, loop.timeControl)
        assertEquals(200_000, loop.remainingMs(PlayerColor.WHITE))
        time.now += 10_000
        assertEquals(190_000, loop.remainingMs(PlayerColor.WHITE))
        assertEquals(150_000, loop.remainingMs(PlayerColor.BLACK))
    }

    @Test
    fun legacySessionWithoutModeKeepsTheOldDefault() {
        val legacy = ActiveGameSession(movesUci = moves, clockWhiteMs = 1, clockBlackMs = 1)
        assertEquals(TimeControl.DEFAULT, legacy.savedTimeControl { TimeControl.DEFAULT })
    }
}

package app.chesstier.qa

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.navigation.LaunchAction
import app.chesstier.navigation.LaunchTarget
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class IdleEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** AC-DEV-05 (#895): `chesstier-debug://challenge?floor=N` libera e abre o desafio do tutor do andar N, sem jogar as lições. */
class DebugChallengeLaunchTest {
    private val floors = 1..Roster.FLOORS

    // AC-DEV-05: a ação abre o desafio do andar pedido, contra o tutor desse andar, para os 12 andares.
    @Test
    fun `AC-DEV-05 the link opens the challenge of the asked floor for floors 1 to 12`() {
        for (floor in floors) {
            val request = LaunchTarget.challenge(mapOf("floor" to "$floor"))!!
            val action = assertIs<LaunchAction.OpenChallenge>(request.action, "floor $floor")
            assertEquals(floor, action.floor)
            assertEquals(Roster.forFloor(floor)!!.id, action.opponent.id, "tutor of floor $floor")
            assertEquals(BackStack(Destination.LessonsMap), request.stack)
            assertTrue(request.skipWelcome)
        }
    }

    // AC-DEV-05: o desafio estava travado ("lessons?floor=2" só deixava o andar aberto); a semente o libera, com os andares de baixo vencidos.
    @Test
    fun `AC-DEV-05 the seed opens that floor's challenge card and wins the floors below`() = runTest {
        for (floor in floors) {
            val store = InMemoryKeyValueStore()
            DebugSeed.forChallenge(mapOf("floor" to "$floor"))!!.apply(store)
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(), engine = IdleEngine(),
                progress = LocalProgressRepository(store),
            ).also { it.initialize() }
            val journey = facade.journey.value
            assertIs<FloorProgress.ChallengeOpen>(journey.floor(floor), "challenge of floor $floor must be open")
            assertEquals(floor, journey.currentFloor)
            (1 until floor).forEach { assertEquals(FloorProgress.Won, journey.floor(it), "floor $it below $floor") }
            (floor + 1..Roster.FLOORS).forEach { assertEquals(FloorProgress.Locked, journey.floor(it), "floor $it above $floor") }
        }
    }

    // AC-DEV-05: andar ausente ou fora de 1..12 não abre nada (nem tutor errado, nem semeia pela metade).
    @Test
    fun `AC-DEV-05 a missing or invalid floor opens nothing`() {
        listOf(emptyMap(), mapOf("floor" to "0"), mapOf("floor" to "13"), mapOf("floor" to "x"), mapOf("floor" to "-1")).forEach {
            assertNull(LaunchTarget.challenge(it), "$it")
            assertNull(DebugSeed.forChallenge(it), "$it")
        }
    }

    // AC-DEV-05: sem o link o resto não muda: `floor=N` das sementes antigas continua só abrindo o andar.
    @Test
    fun `AC-DEV-05 the plain floor seed still leaves the challenge closed`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed.parse(mapOf("floor" to "2"))!!.apply(store)
        assertEquals(FloorProgress.Unlocked, LocalProgressRepository(store).getJourney().floor(2))
    }
}

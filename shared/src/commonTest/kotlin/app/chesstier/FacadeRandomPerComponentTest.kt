package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-REL-09 (gate de regressão estável, #741): no modo de teste de print o lance ao acaso do adversário e o diretor de comentários
 * têm cada um o seu Random. Se dividissem o fluxo, a ordem dos sorteios (que depende de qual coroutine chega primeiro, ou seja, da
 * velocidade do runner) mudaria o lance do adversário e o balão do coach entre rodadas.
 */
class FacadeRandomPerComponentTest {
    /** Conta os sorteios que saem deste fluxo. */
    private class Counting(seed: Int) : Random() {
        private val inner = Random(seed)
        var draws = 0
            private set
        override fun nextBits(bitCount: Int): Int { draws++; return inner.nextBits(bitCount) }
    }

    private fun facade(random: Random, engine: Random?, director: Random?) = TrainingFacade(
        board = MockChessnutBoard(), random = random,
        engineRandom = engine ?: random, directorRandom = director ?: random,
    )

    private suspend fun playScholarOpening(f: TrainingFacade) = withContext(Dispatchers.Default) {
        withTimeout(30_000) {
            f.initialize(); f.completeFirstSteps()
            f.setOpponentElo(600) // abaixo de 1100 o Stockfish iniciante joga parte dos lances ao acaso (WeakeningEngine)
            f.startGame(PlayerColor.WHITE)
            f.simulateUci("e2e4"); f.simulateUci("g1f3")
            f.moves.first { it.size >= 4 } // a resposta do oponente chega fora da thread principal
        }
    }

    @Test
    fun engineAndDirectorDrawFromTheirOwnRandomNotFromTheSharedOne() = runTest {
        val shared = Counting(1); val engine = Counting(2); val director = Counting(3)
        val f = facade(shared, engine, director)
        val sharedBefore = shared.draws
        playScholarOpening(f)
        assertTrue(engine.draws > 0, "o lance ao acaso do oponente deve sortear do Random do motor (sorteios: ${engine.draws})")
        assertEquals(0, shared.draws - sharedBefore, "o Random do facade não deve servir ao motor nem ao diretor (sorteios extras: ${shared.draws - sharedBefore})")
    }

    @Test
    fun withoutSeparateRandomsTheSharedOneIsUsedAsBefore() = runTest {
        val shared = Counting(1)
        playScholarOpening(facade(shared, null, null))
        assertTrue(shared.draws > 0, "sem Random próprio, o do facade segue servindo a todos (app real)")
    }

    @Test
    fun opponentReplyDoesNotDependOnHowMuchTheDirectorDrew() = runTest {
        val replies = listOf(Random(11), Random(99)).map { directorSeed ->
            val f = facade(Random(1), Random(7), directorSeed)
            playScholarOpening(f)
            f.moves.value
        }
        assertEquals(replies[0], replies[1], "mesma semente do motor, diretores diferentes: mesmos lances")
    }
}

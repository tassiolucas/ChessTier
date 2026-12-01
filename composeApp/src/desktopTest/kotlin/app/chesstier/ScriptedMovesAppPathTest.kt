package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveQuality
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.qa.debugFreeMatch
import app.chesstier.ui.createDefaultCoachWriter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-VOZ-07 (docs/aceite/voz.md), QA #766 (3ª reprovação): o `free-match?moves=` tinha de jogar a lista no aparelho e a Vienense/Londres
 * tinham de ser teoria. O caminho é o do app: redator padrão (`createDefaultCoachWriter`: carregador do livro completo pelo recurso
 * `openings.tsv` em `Dispatchers.Default` e `OpeningBook.awaitFullBook` ligado a ele, igual no Android), o facade e o `ScriptedEngine`.
 * Nenhum livro de teste: o que `moves=` joga é lido do mesmo livro que o app usa.
 */
class ScriptedMovesAppPathTest {
    /** Só responde depois do fim do roteiro (a lista termina num lance do jogador): por isso a conferência olha o prefixo, não a partida toda. */
    private class NoEngine : ChessEngine {
        override suspend fun start(settings: EngineSettings) {}
        override suspend fun stop() {}
        override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
        override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
    }

    private fun play(moves: String): TrainingFacade = runBlocking {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = NoEngine(), analyst = MaterialAnalysisEngine(),
            progress = LocalProgressRepository(InMemoryKeyValueStore()),
            writer = createDefaultCoachWriter(Random(1)),
        )
        facade.setTeachMode(TeachMode.NEVER)
        facade.initialize()
        val setup = debugFreeMatch(mapOf("moves" to moves, "oelo" to "800", "color" to "white"))!!
        facade.beginFreeMatch(setup)
        facade.startMarkedGame(null)
        withTimeout(120_000) { facade.playedUci.first { it.size == setup.script.size } }
        assertEquals(setup.script, facade.playedUci.value.take(setup.script.size), "o atalho moves= tem de jogar a lista inteira, os dois lados")
        withTimeout(60_000) { facade.analyses.first { list -> list.any { it.ply == setup.script.size } } }
        facade
    }

    @Test
    fun viennaIsPlayedByTheShortcutAndReadAsTheoryByTheAppsBook() {
        val facade = play("e4,e5,Nc3")
        assertEquals(MoveQuality.BOOK, facade.analyses.value.first { it.ply == 3 }.quality, "2.Nc3 é a Vienense: teoria no livro do app")
    }

    @Test
    fun londonIsPlayedByTheShortcutAndReadAsTheoryByTheAppsBook() {
        val facade = play("d4,d5,Bf4")
        assertEquals(MoveQuality.BOOK, facade.analyses.value.first { it.ply == 3 }.quality, "2.Bf4 é o Londres: teoria no livro do app")
    }
}

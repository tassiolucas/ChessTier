package app.chesstier.sim

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.replayMoves
import app.chesstier.game.PlayerColor
import app.chesstier.insight.Concept
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleEvent
import app.chesstier.sim.Posicoes.INICIAL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Vê mate em 1 na posição do mate pastor (a melhor linha muito à frente da segunda); nas outras, uma linha sem graça. */
private class VigiaDeMate : AnalysisEngine {
    override val name = "vigia"
    override suspend fun stop() {}
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        val lances = ChessGame.fromFen(fen).legalMoves().map { it.uci() }
        val linhas = if (chave(fen) == chave(FEN_DO_MATE)) {
            listOf(Line(Eval(mate = 1), listOf("h5f7")), Line(Eval(cp = 0), listOf("d2d3")))
        } else {
            listOf(Line(Eval(cp = 0), listOf(lances.first())))
        }
        return PositionAnalysis(fen, linhas, 10)
    }

    companion object {
        /** Depois de 1.e4 e5 2.Dh5 Cc6 3.Bc4 Cf6?: as brancas têm Dxf7#. */
        val ATE_O_ERRO = listOf("e2e4", "e7e5", "d1h5", "b8c6", "f1c4", "g8f6")
        val FEN_DO_MATE = replayMoves(ATE_O_ERRO, ChessGame.STARTING_FEN)!!.game.fen()
        private fun chave(fen: String) = fen.split(' ').take(4)
    }
}

/** #65: a tática que passa na partida vira quebra-cabeça (achada: evento e uma vez; perdida: guardada com a posição certa). */
class CenariosPuzzlesDaPartidaTest {
    private val respostas = listOf("e7e5", "b8c6", "g8f6")

    private suspend fun Simulacao.jogarAteATatica() {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e4")
        esperar("e5") { lances.size == 2 }
        tocar("d1h5")
        esperar("Cc6") { lances.size == 4 }
        tocar("f1c4")
        esperar("Cf6") { lances.size == 6 }
        esperar("análise do lance 6", timeoutMs = 15_000) { analises.size == 6 }
    }

    @Test
    fun taticaAchada() = simular("puzzle-da-partida-achada", analista = VigiaDeMate(), oponente = respostas) {
        jogarAteATatica()
        tocar("h5f7")
        esperar("o app registra a tática achada", timeoutMs = 15_000) { puzzleEventos.isNotEmpty() }
        conferir("evento: achou o mate pela primeira vez") {
            puzzleEventos == listOf(PuzzleEvent.Found(Concept.CHECKMATE, firstTime = true))
        }
        conferir("a partida terminou em mate") { facade.gameOver.value != null }
        print("tatica-achada")
        val guardados = facade.gamePuzzles()
        assertEquals(1, guardados.size)
        conferir("o puzzle guardado é o mate achado, na posição certa") {
            guardados.single().found && guardados.single().fen == VigiaDeMate.FEN_DO_MATE && guardados.single().solutionUci == "h5f7"
        }
    }

    @Test
    fun taticaPerdida() = simular("puzzle-da-partida-perdida", analista = VigiaDeMate(), oponente = respostas + listOf("a7a6")) {
        jogarAteATatica()
        tocar("d2d3")
        esperar("o app guarda a tática perdida", timeoutMs = 15_000) { puzzleEventos.isNotEmpty() }
        conferir("evento: perdeu o mate") { puzzleEventos == listOf(PuzzleEvent.Missed(Concept.CHECKMATE)) }
        print("tatica-perdida")
        val guardados = facade.gamePuzzles()
        assertEquals(1, guardados.size)
        conferir("o puzzle guardado é o mate perdido, na posição certa") {
            !guardados.single().found && guardados.single().fen == VigiaDeMate.FEN_DO_MATE && guardados.single().solutionUci == "h5f7"
        }
    }
}

/**
 * #66: resolver um quebra-cabeça com o Chessnut ligado. A entrada de lance do modo puzzle ainda é só a da tela
 * (`puzzleMove`); aqui o cenário prova que o treino não mexe nas peças da mesa.
 *
 * Desde #439 (Chessnut resolve puzzles) a mesa ainda na posição inicial recebe o pedido de arrumar a posição do
 * puzzle: os LEDs acendem pedindo isso (PuzzleTableNotice.SET_UP). Antes o teste exigia LEDs apagados, o que
 * deixou de valer; o que continua valendo é: lances pela tela não mudam as peças e os LEDs só mostram esse pedido.
 */
class CenariosTreinarTest {
    private val fen = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"
    private val mateEm2 = Puzzle("p-mate2", fen, listOf("a1a7", "g8f8", "b2b8"), 1200, setOf(Concept.CHECKMATE))

    @Test
    fun resolverPuzzleComChessnutLigado() = simular(
        "treinar-puzzle-com-chessnut",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        bancoDePuzzles = PuzzleBank(listOf(mateEm2)),
    ) {
        abrirJogar()
        val mesa = posicaoNoChessnut
        conferir("abre o puzzle de mate") { kotlinx.coroutines.runBlocking { facade.startPuzzle(Concept.CHECKMATE) } }
        conferir("a tela mostra a posição do puzzle") { facade.puzzleRun.value?.fen == fen }
        print("puzzle-aberto")
        val pedidoDeArrumar = leds
        conferir("a mesa fora da posição pede para arrumar (LEDs acesos)") {
            facade.puzzleTableNotice.value == app.chesstier.puzzle.PuzzleTableNotice.SET_UP && pedidoDeArrumar.isNotEmpty()
        }
        val erro = kotlinx.coroutines.runBlocking { facade.puzzleMove("a1a2") }
        conferir("lance errado é recusado e conta o erro") { erro !is PuzzleAttempt.Correct && facade.puzzleRun.value?.mistakes == 1 }
        val primeiro = kotlinx.coroutines.runBlocking { facade.puzzleMove("a1a7") }
        assertIs<PuzzleAttempt.Correct>(primeiro)
        conferir("o adversário responde Rf8 do roteiro") { primeiro.reply?.uci() == "g8f8" }
        val ultimo = kotlinx.coroutines.runBlocking { facade.puzzleMove("b2b8") }
        conferir("mate resolve o puzzle") { (ultimo as? PuzzleAttempt.Correct)?.solved == true && facade.puzzleRun.value?.solved == true }
        print("puzzle-resolvido")
        conferir("o treino registra o puzzle resolvido") { "p-mate2" in facade.puzzleTraining.value.solved }
        conferir("as peças da mesa seguem intactas e os LEDs não mostram lance nenhum do treino") {
            posicaoNoChessnut == mesa && leds.all { it in pedidoDeArrumar }
        }
    }
}

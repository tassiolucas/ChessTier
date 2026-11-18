package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.insight.Concept
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleTableNotice
import kotlin.test.Test

/** #66: o Chessnut simulado resolve um mate em 2 do Treinar: lance na mesa vira tentativa, LEDs mostram a resposta. */
class CenariosPuzzleNoChessnutTest {
    private val fen = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"
    // Ta7, ...Rf8, Tb8#
    private val mateEm2 = Puzzle("p-mate2", fen, listOf("a1a7", "g8f8", "b2b8"), 1200, setOf(Concept.CHECKMATE))

    @Test
    fun resolveMateEm2NaMesa() = simular(
        "treinar-puzzle-no-chessnut",
        chessnut = SimulatedChessnutBoard(placement = Posicoes.INICIAL),
        bancoDePuzzles = PuzzleBank(listOf(mateEm2)),
    ) {
        abrirJogar()
        conferir("abre o puzzle de mate") { kotlinx.coroutines.runBlocking { facade.startPuzzle(Concept.CHECKMATE) } }
        conferir("a mesa ainda está na posição inicial: pede para arrumar") {
            facade.puzzleTableNotice.value == PuzzleTableNotice.SET_UP && leds.isNotEmpty()
        }
        arrumar("monta a posição do puzzle", ChessGame.fromFen(fen).placement)
        esperar("LEDs apagam com a mesa certa") { leds.isEmpty() && facade.puzzleTableNotice.value == null }
        print("mesa-pronta")

        mover("joga a torre a1 para a2 (errado)", "a1" to "", "a2" to "R")
        esperar("o erro conta e pede para desfazer na mesa") {
            facade.puzzleRun.value?.mistakes == 1 && facade.puzzleTableNotice.value == PuzzleTableNotice.UNDO && leds == setOf("a1", "a2")
        }
        print("pede-para-desfazer")
        mover("desfaz o lance", "a2" to "", "a1" to "R")
        esperar("LEDs apagam") { leds.isEmpty() && facade.puzzleTableNotice.value == null }

        mover("joga Ta7", "a1" to "", "a7" to "R")
        esperar("LEDs mostram a resposta do roteiro (Rg8-f8)") {
            leds == setOf("g8", "f8") && facade.puzzleTableNotice.value == PuzzleTableNotice.PLAY_REPLY
        }
        print("mostra-a-resposta")
        mover("joga a resposta do adversário", "g8" to "", "f8" to "k")
        esperar("LEDs apagam") { leds.isEmpty() }

        mover("joga Tb8#", "b2" to "", "b8" to "R")
        esperar("mate resolve o puzzle") { facade.puzzleRun.value?.solved == true }
        print("puzzle-resolvido")
        conferir("o treino registra o puzzle (com 1 erro, fora da fila limpa)") {
            "p-mate2" in facade.puzzleTraining.value.solved && leds.isEmpty()
        }
    }
}

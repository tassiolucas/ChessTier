package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.data.ActiveGameSession
import app.chesstier.game.PlayerColor
import app.chesstier.sim.Posicoes.INICIAL
import kotlin.test.Test

/** Conexão do Chessnut: liga antes, liga depois, cai e volta em cada momento da partida. */
class CenariosConexaoTest {

    @Test
    fun conectaAntesDaPartida() = simular(
        "conexao-liga-antes-da-partida",
        chessnut = SimulatedChessnutBoard(placement = INICIAL, connected = false),
        oponente = listOf("e7e5"),
    ) {
        abrirJogar()
        conferir("nenhuma partida em andamento") { !partidaAtiva }
        print("antes-de-ligar")
        conectar()
        esperar("a coach vê o Chessnut pronto") { disse("Já está na posição inicial") }
        conferir("nenhum LED aceso") { leds.isEmpty() }
        print("chessnut-pronto")
        novaPartida(PlayerColor.WHITE)
        esperar("a partida começa no Chessnut") { partidaAtiva && !naTela }
        jogar("e2e4")
        esperar("o lance entra e o oponente responde") { lances == listOf("e4", "e5") }
        conferir("LEDs pedem o lance do oponente") { leds == setOf("e7", "e5") }
        print("lance-do-oponente")
    }

    @Test
    fun desligadoMostraOTabuleiroNaTela() = simular(
        "conexao-desligado-mostra-a-tela",
        chessnut = SimulatedChessnutBoard(placement = INICIAL, connected = false),
        defeitoConhecido = "#37",
    ) {
        abrirJogar()
        esperar("com o Chessnut desligado, o tabuleiro é o da tela", timeoutMs = 1_500) { naTela }
    }

    @Test
    fun caiEVoltaVariasVezes() = simular(
        "conexao-cai-e-volta-varias-vezes",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        repeat(3) { vez ->
            desconectar()
            esperar("${vez + 1}ª queda: a partida vai para a tela") { naTela }
            conectar()
            esperar("${vez + 1}ª volta: a partida volta para o Chessnut") { !naTela }
            esperar("${vez + 1}ª volta: peças certas, nada a arrumar") { leds.isEmpty() }
        }
        conferir("nenhum lance perdido") { lances == listOf("e4", "e5") }
        print("depois-de-tres-quedas")
        jogar("g1f3")
        esperar("a partida segue no Chessnut") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
        executarOponente("b8c6")
    }

    @Test
    fun caiDuranteAArrumacao() = simular(
        "conexao-cai-durante-a-arrumacao",
        chessnut = SimulatedChessnutBoard(placement = INICIAL, connected = false),
        sessaoSalva = ActiveGameSession(movesUci = listOf("e2e4", "e7e5")),
        oponente = listOf("b8c6"),
    ) {
        abrirJogar()
        esperar("retoma na tela") { naTela && lances == listOf("e4", "e5") }
        conectar()
        esperar("LEDs nas casas a arrumar") { leds == setOf("e2", "e4", "e7", "e5") }
        gestos("arruma só o peão branco", "e2" to "", "e4" to "P")
        esperar("sobram as casas do peão preto") { leds == setOf("e7", "e5") }
        desconectar()
        esperar("a partida vai para a tela") { naTela }
        conectar()
        esperar("volta pedindo só o que falta") { !naTela && leds == setOf("e7", "e5") }
        print("volta-no-meio-da-arrumacao")
        gestos("arruma o peão preto", "e7" to "", "e5" to "p")
        esperar("tudo arrumado") { leds.isEmpty() }
        jogar("g1f3")
        esperar("a partida segue") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
    }

    @Test
    fun caiComOLanceDoOponentePendente() = simular(
        "conexao-cai-com-lance-do-oponente-pendente",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        esperar("LEDs pedem e7→e5") { leds == setOf("e7", "e5") }
        desconectar()
        esperar("a partida vai para a tela") { naTela }
        conferir("o lance do oponente continua na partida") { lances == listOf("e4", "e5") }
        print("na-tela-com-lance-pendente")
        conectar()
        esperar("volta para o Chessnut pedindo o lance do oponente") { !naTela && leds == setOf("e7", "e5") }
        gestos("executa e7→e5", "e7" to "", "e5" to "p")
        esperar("LEDs apagam") { leds.isEmpty() }
        jogar("g1f3")
        esperar("a partida segue") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
    }

    @Test
    fun lanceNaTelaComOChessnutDesligado() = simular(
        "conexao-lance-na-tela-e-religa",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("e7e5", "b8c6", "g8f6"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("e7e5")
        desconectar()
        esperar("a partida vai para a tela") { naTela }
        tocar("g1f3")
        esperar("joga na tela e o oponente responde") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
        conectar()
        esperar("LEDs mostram o que mudou enquanto estava desligado") { !naTela && leds == setOf("g1", "f3", "b8", "c6") }
        print("religou-com-lances-novos")
        arrumar("arruma a posição da partida", Posicoes.apos("e2e4", "e7e5", "g1f3", "b8c6"))
        esperar("LEDs apagam") { leds.isEmpty() }
        jogar("f1c4")
        esperar("a partida segue no Chessnut") { lances.size == 6 }
        executarOponente("g8f6")
    }
}

package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.data.ActiveGameSession
import app.chesstier.game.PlayerColor
import kotlin.test.Test

/**
 * Cenários de ponta a ponta da tela Jogar (#1): partida na tela, retomada, Chessnut conectando e caindo,
 * lance errado no tabuleiro e partida terminada. Cada um grava linha do tempo, log e prints em build/simulador.
 */
class CenariosJogarTest {
    private val inicial = ChessGame.STARTING_PLACEMENT
    private val depoisDeE4E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR"
    /** Fim do mate do louco (1.f3 e5 2.g4 Dh4#), como as peças ficam no tabuleiro. */
    private val mateDoLouco = "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR"

    @Test
    fun partidaNaTelaAteOMate() = simular("partida-na-tela-ate-o-mate", oponente = listOf("e7e5", "d8h4")) {
        abrirJogar()
        conferir("abre com as peças na posição inicial") { facade.placement.value == inicial }
        print("jogar-sem-partida")
        novaPartida(PlayerColor.WHITE)
        tocar("f2f3")
        esperar("o oponente responde e5") { lances == listOf("f3", "e5") }
        tocar("g2g4")
        esperar("mate do louco encerra a partida") { facade.gameOver.value?.result == "0-1" }
        conferir("a partida para") { !partidaAtiva }
        print("fim-de-partida")
    }

    @Test
    fun retomadaComChessnutConectandoDepois() = simular(
        "retomada-chessnut-conecta-depois",
        chessnut = SimulatedChessnutBoard(placement = inicial, connected = false),
        sessaoSalva = ActiveGameSession(movesUci = listOf("e2e4", "e7e5")),
        oponente = listOf("b8c6"),
    ) {
        abrirJogar()
        conferir("a linha do tempo começa na tela (Chessnut desconectado)") { primeiroRegistro("tabuleiro") == "na tela" }
        conferir("retomar a primeira partida não dá boas-vindas de primeira vez") { !disse("Prazer em te conhecer") }
        esperar("retoma a partida na tela") { naTela && lances == listOf("e4", "e5") }
        conferir("a fala de abertura é a de retomada") { falas.any { it.intent == app.chesstier.coach.director.Intent.RESUME } && falas.none { it.intent == app.chesstier.coach.director.Intent.START } }
        print("retomada-na-tela")

        conectar()
        esperar("a partida passa para o Chessnut") { !naTela }
        esperar("LEDs nas casas a arrumar") { leds == setOf("e2", "e4", "e7", "e5") }
        conferir("a tela mostra a posição esperada, não a do Chessnut") { posicaoNaTela == depoisDeE4E5 }
        conferir("a tela marca as mesmas casas dos LEDs") { casasMarcadas == leds }
        print("arrumando-o-tabuleiro")
        arrumar("coloca as peças na posição da partida", depoisDeE4E5)
        esperar("LEDs apagam com a posição certa") { leds.isEmpty() }
        conferir("a marcação some junto com os LEDs") { casasMarcadas.isEmpty() }

        mover("dama d1 para d4, atravessando o peão (ilegal)", "d1" to "", "d4" to "Q")
        esperar("LEDs na casa errada e na de origem") { leds == setOf("d1", "d4") }
        print("lance-ilegal")
        mover("volta a dama para d1", "d4" to "", "d1" to "Q")
        esperar("LEDs apagam com a peça de volta") { leds.isEmpty() }

        mover("Cf3", "g1" to "", "f3" to "N")
        esperar("o lance entra e o oponente responde Cc6") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
        esperar("LEDs mostram o lance do oponente") { leds == setOf("b8", "c6") }
        print("lance-do-oponente")
    }

    @Test
    fun partidaTerminadaGuiaAPosicaoInicial() = simular(
        "partida-terminada-guia-posicao-inicial",
        chessnut = SimulatedChessnutBoard(placement = mateDoLouco, connected = false),
        sessaoSalva = ActiveGameSession(
            movesUci = listOf("f2f3", "e7e5", "g2g4", "d8h4"),
            finished = true, result = "0-1", resultReason = "xeque-mate",
        ),
    ) {
        abrirJogar()
        esperar("mostra o resultado e a opção de nova partida") { facade.gameOver.value != null && !partidaAtiva }
        print("partida-terminada")

        conectar()
        esperar("LEDs guiam para a posição inicial") {
            leds == setOf("d8", "e7", "e5", "h4", "f2", "f3", "g2", "g4")
        }
        conferir("a tela continua na posição final") { facade.placement.value == mateDoLouco }
        print("guiando-posicao-inicial")
        arrumar("arruma a posição inicial", inicial)
        esperar("tudo pronto") { leds.isEmpty() && disse("Tudo pronto") }

        novaPartida(PlayerColor.WHITE)
        esperar("a nova partida começa no Chessnut") { partidaAtiva && !naTela }
        print("nova-partida-no-chessnut")
    }

    @Test
    fun chessnutCaiNoMeioDaPartida() = simular(
        "chessnut-cai-no-meio",
        chessnut = SimulatedChessnutBoard(placement = inicial, connected = true),
        sessaoSalva = ActiveGameSession(movesUci = listOf("e2e4", "e7e5")),
        oponente = listOf("b8c6"),
    ) {
        abrirJogar()
        esperar("arrumando o tabuleiro") { leds == setOf("e2", "e4", "e7", "e5") }
        arrumar("coloca a posição da partida", depoisDeE4E5)
        esperar("LEDs apagam") { leds.isEmpty() }

        desconectar()
        esperar("a partida volta para a tela") { naTela }
        conferir("nenhum lance perdido") { lances == listOf("e4", "e5") }
        conferir("a coach avisa") { disse("desconectou") }
        tocar("g1f3")
        esperar("segue na tela") { lances == listOf("e4", "e5", "Nf3", "Nc6") }
        print("seguindo-na-tela")
    }

    @Test
    fun novaPartidaComTabuleiroBaguncado() = simular(
        "nova-partida-com-tabuleiro-baguncado",
        chessnut = SimulatedChessnutBoard(placement = depoisDeE4E5, connected = true),
    ) {
        abrirJogar()
        esperar("LEDs guiam para a posição inicial") { leds == setOf("e2", "e4", "e7", "e5") }
        novaPartida(PlayerColor.WHITE)
        conferir("não começa com as peças fora do lugar") { !partidaAtiva }
        conferir("a coach pede para arrumar") { disse("posição inicial") }
        print("pedindo-para-arrumar")
        arrumar("arruma a posição inicial", inicial)
        esperar("tudo pronto") { leds.isEmpty() && disse("Tudo pronto") }
        novaPartida(PlayerColor.WHITE)
        esperar("a partida começa no Chessnut") { partidaAtiva && !naTela }
    }

    @Test
    fun semPartidaSalvaSaudaComoDePrimeiraVez() = simular("saudacao-sem-partida-salva", oponente = emptyList(), apresentados = setOf("sarah")) {
        abrirJogar()
        conferir("sem partida salva, a tutora dá as boas-vindas de primeira vez (AC-TUT-04)") { disseSaudacaoDePrimeiraVez() }
        conferir("e não é o 'bom te ver de volta' de quem já foi saudado") { !disse("Bom te ver de volta") && !disse("Que bom que voltou") }
        conferir("e não fala de retomada") { falas.none { it.intent == app.chesstier.coach.director.Intent.RESUME } }
        conferir("a linha do tempo começa na tela") { primeiroRegistro("tabuleiro") == "na tela" }
        print("saudacao-primeira-vez")
    }

    @Test
    fun partidaTerminadaNaoRetomaESaudaNormalmente() = simular(
        "saudacao-partida-terminada",
        apresentados = setOf("sarah"), // AC-VOZ-16: a saudação normal é da Sarah já apresentada
        sessaoSalva = ActiveGameSession(movesUci = listOf("f2f3", "e7e5", "g2g4", "d8h4"), finished = true, result = "0-1"),
    ) {
        abrirJogar()
        conferir("partida já terminada: a saudação normal sai (AC-TUT-04)") { disseSaudacaoDePrimeiraVez() }
        conferir("não retoma a partida terminada") { falas.none { it.intent == app.chesstier.coach.director.Intent.RESUME } && !partidaAtiva }
        print("saudacao-partida-terminada")
    }

    /**
     * AC-TUT-04: a apresentação de primeira vez sai uma vez só. Desde o #658 a Sarah a sorteia no catálogo (MAPA.conhecer.1 ou .2,
     * como diz o VoiceOpeningRealPathTest), então o teste aceita as duas variantes em vez de uma frase fixa.
     */
    private fun Simulacao.disseSaudacaoDePrimeiraVez(): Boolean =
        disse("Prazer em te conhecer") || disse("Muito prazer")
}

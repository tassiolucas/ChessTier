package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.game.PlayerColor
import app.chesstier.sim.Posicoes.Bagunca
import app.chesstier.sim.Posicoes.INICIAL
import app.chesstier.sim.Posicoes.INICIAL_GIRADA
import kotlin.test.Test

/** Arrumar o Chessnut para começar: vazio, peças trocadas, faltando, sobrando, bagunças aleatórias e tabuleiro girado. */
class CenariosArrumacaoTest {

    @Test
    fun tabuleiroVazioPecaAPeca() = simular(
        "arrumacao-tabuleiro-vazio-peca-a-peca",
        chessnut = SimulatedChessnutBoard(placement = "8/8/8/8/8/8/8/8"),
    ) {
        abrirJogar()
        esperar("as 32 casas da posição inicial acendem") { leds.size == 32 }
        print("tabuleiro-vazio")
        val inicial = Posicoes.matriz(INICIAL)
        // Brancas primeiro (fileiras 1 e 2), depois pretas (8 e 7), uma peça por vez.
        for (fileira in listOf(1, 2, 8, 7)) {
            for (coluna in 'a'..'h') {
                val casa = "$coluna$fileira"
                chessnut.edit(casa to inicial[8 - fileira][coluna - 'a'])
            }
            val faltam = 32 - 8 * (listOf(1, 2, 8, 7).indexOf(fileira) + 1)
            esperar("fileira $fileira pronta: faltam $faltam casas") { leds.size == faltam }
            if (fileira == 2) print("brancas-arrumadas")
        }
        esperar("tudo pronto") { leds.isEmpty() && disse("Tudo pronto") }
        novaPartida(PlayerColor.WHITE)
        esperar("a partida começa no Chessnut") { partidaAtiva && !naTela }
    }

    @Test
    fun reiEDamaTrocados() = simular(
        "arrumacao-rei-e-dama-trocados",
        chessnut = SimulatedChessnutBoard(placement = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBKQBNR"),
    ) {
        abrirJogar()
        esperar("LEDs em d1 e e1") { leds == setOf("d1", "e1") }
        novaPartida(PlayerColor.WHITE)
        conferir("não começa com as peças trocadas") { !partidaAtiva }
        print("rei-e-dama-trocados")
        gestos("destroca rei e dama", "d1" to "", "e1" to "", "d1" to "Q", "e1" to "K")
        esperar("tudo pronto") { leds.isEmpty() && disse("Tudo pronto") }
    }

    @Test
    fun pecaFaltandoEPecaSobrando() = simular(
        "arrumacao-peca-faltando-e-sobrando",
        chessnut = SimulatedChessnutBoard(placement = "rnb1kbnr/pppppppp/8/8/4P3/8/PPPPPPPP/RNBQKBNR"),
    ) {
        abrirJogar()
        esperar("LEDs na dama que falta e no peão que sobra") { leds == setOf("d8", "e4") }
        print("faltando-e-sobrando")
        gestos("coloca a dama preta", "d8" to "q")
        esperar("sobra só o peão") { leds == setOf("e4") }
        gestos("tira o peão a mais", "e4" to "")
        esperar("tudo pronto") { leds.isEmpty() && disse("Tudo pronto") }
    }

    @Test
    fun baguncasAleatorias() = simular(
        "arrumacao-baguncas-aleatorias",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
    ) {
        abrirJogar()
        esperar("começa na posição inicial") { disse("Já está na posição inicial") }
        var n = 0
        for (tipo in Bagunca.entries) {
            for (semente in 1..4) {
                n++
                val posicao = Posicoes.bagunca(tipo, semente)
                val esperado = Posicoes.diferencas(posicao, inicialMaisProxima(posicao))
                arrumar("bagunça $n ($tipo, semente $semente): $posicao", posicao)
                esperar("LEDs exatamente nas ${esperado.size} casas a arrumar") { leds == esperado }
                if (semente == 1) {
                    novaPartida(PlayerColor.WHITE)
                    conferir("não começa bagunçado") { !partidaAtiva }
                    print("bagunca-${tipo.name.lowercase()}")
                }
            }
        }
        arrumar("arruma a posição inicial", INICIAL)
        esperar("tudo pronto") { leds.isEmpty() && disse("Tudo pronto") }
        novaPartida(PlayerColor.WHITE)
        esperar("a partida começa no Chessnut") { partidaAtiva && !naTela }
    }

    @Test
    fun tabuleiroGiradoJogandoDePretas() = simular(
        "arrumacao-tabuleiro-girado-de-pretas",
        chessnut = SimulatedChessnutBoard(placement = INICIAL_GIRADA),
        oponente = listOf("e2e4"),
    ) {
        abrirJogar()
        esperar("aceita a posição inicial girada") { disse("Já está na posição inicial") && leds.isEmpty() }
        novaPartida(PlayerColor.BLACK)
        esperar("a partida começa no Chessnut") { partidaAtiva && !naTela }
        // No tabuleiro girado, e2→e4 das brancas fica em d7→d5 nas casas do Chessnut.
        esperar("LEDs pedem e2→e4 nas casas giradas (d7, d5)") { leds == setOf("d7", "d5") }
        print("girado-lance-do-oponente")
        arrumar("executa e2→e4 (d7→d5 no Chessnut)", Posicoes.girar(Posicoes.apos("e2e4")))
        esperar("LEDs apagam") { leds.isEmpty() }
        arrumar("joga e7→e5 (d2→d4 no Chessnut)", Posicoes.girar(Posicoes.apos("e2e4", "e7e5")))
        esperar("o lance entra") { lances.take(2) == listOf("e4", "e5") }
    }
}

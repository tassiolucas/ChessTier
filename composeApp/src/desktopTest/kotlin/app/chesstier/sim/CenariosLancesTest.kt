package app.chesstier.sim

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.data.ActiveGameSession
import app.chesstier.sim.Posicoes.INICIAL
import kotlin.test.Test

/** Lances especiais feitos com a mão no Chessnut: roques, en passant, capturas e promoção. */
class CenariosLancesTest {
    private val italiana = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "f8c5")

    private fun italianaNoChessnut() = SimulatedChessnutBoard(placement = Posicoes.apos(italiana))
    private val sessaoItaliana = ActiveGameSession(movesUci = italiana)

    @Test
    fun roquePequenoReiPrimeiro() = simular(
        "lances-roque-pequeno-rei-primeiro",
        chessnut = italianaNoChessnut(), sessaoSalva = sessaoItaliana, oponente = listOf("g8f6"),
    ) {
        abrirJogar()
        esperar("retoma no Chessnut sem nada a arrumar") { !naTela && partidaAtiva && leds.isEmpty() }
        gestos("roque: rei e1→g1, depois torre h1→f1", "e1" to "", "g1" to "K", "h1" to "", "f1" to "R")
        esperar("entra O-O") { lances.getOrNull(6) == "O-O" }
        conferir("nenhum aviso de lance ilegal") { eventos("placement_unrecognized") == 0 }
        executarOponente("g8f6")
        print("depois-do-roque")
    }

    @Test
    fun roquePequenoTorrePrimeiro() = simular(
        "lances-roque-pequeno-torre-primeiro",
        chessnut = italianaNoChessnut(), sessaoSalva = sessaoItaliana, oponente = listOf("g8f6"),
    ) {
        abrirJogar()
        esperar("retoma no Chessnut") { !naTela && partidaAtiva && leds.isEmpty() }
        // Torre h1→f1 sozinha já é um lance legal (Tf1); o app espera o rei completar o roque.
        gestos("torre h1→f1", "h1" to "", "f1" to "R")
        pausa(800)
        conferir("ainda não aceitou Tf1") { lances.size == 6 }
        gestos("rei e1→g1", "e1" to "", "g1" to "K")
        esperar("entra O-O, não Rf1") { lances.getOrNull(6) == "O-O" }
        executarOponente("g8f6")
    }

    @Test
    fun torreSemRoqueViraLanceDepoisDaEspera() = simular(
        "lances-torre-f1-sem-roque",
        chessnut = italianaNoChessnut(), sessaoSalva = sessaoItaliana, oponente = listOf("g8f6"),
    ) {
        abrirJogar()
        esperar("retoma no Chessnut") { !naTela && partidaAtiva && leds.isEmpty() }
        gestos("torre h1→f1 e para", "h1" to "", "f1" to "R")
        esperar("depois da espera entra Rf1", timeoutMs = 6_000) { lances.getOrNull(6) == "Rf1" }
        executarOponente("g8f6")
    }

    @Test
    fun roqueGrande() = simular(
        "lances-roque-grande",
        chessnut = SimulatedChessnutBoard(placement = Posicoes.apos("d2d4", "d7d5", "c1f4", "c8f5", "b1c3", "b8c6", "d1d2", "e7e6")),
        sessaoSalva = ActiveGameSession(movesUci = listOf("d2d4", "d7d5", "c1f4", "c8f5", "b1c3", "b8c6", "d1d2", "e7e6")),
        oponente = listOf("g8f6"),
    ) {
        abrirJogar()
        esperar("retoma no Chessnut") { !naTela && partidaAtiva && leds.isEmpty() }
        gestos("roque grande: rei e1→c1, torre a1→d1", "e1" to "", "c1" to "K", "a1" to "", "d1" to "R")
        esperar("entra O-O-O") { lances.getOrNull(8) == "O-O-O" }
        executarOponente("g8f6")
        print("depois-do-roque-grande")
    }

    @Test
    fun enPassant() = simular(
        "lances-en-passant",
        chessnut = SimulatedChessnutBoard(placement = Posicoes.apos("e2e4", "a7a6", "e4e5", "d7d5")),
        sessaoSalva = ActiveGameSession(movesUci = listOf("e2e4", "a7a6", "e4e5", "d7d5")),
        oponente = listOf("g8f6"),
    ) {
        abrirJogar()
        esperar("retoma no Chessnut") { !naTela && partidaAtiva && leds.isEmpty() }
        gestos("en passant: e5→d6 e tira o peão de d5", "e5" to "", "d6" to "P", "d5" to "")
        esperar("entra exd6") { lances.getOrNull(4) == "exd6" }
        executarOponente("g8f6")
        print("depois-do-en-passant")
    }

    @Test
    fun capturasDosDoisJeitos() = simular(
        "lances-capturas",
        chessnut = SimulatedChessnutBoard(placement = INICIAL),
        oponente = listOf("d7d5", "d8d5"),
    ) {
        comecarNoChessnut()
        jogar("e2e4")
        executarOponente("d7d5")
        // Jeito 1: tira a peça capturada primeiro.
        gestos("exd5 tirando o peão preto primeiro", "d5" to "", "e4" to "", "d5" to "P")
        esperar("entra exd5") { lances.getOrNull(2) == "exd5" }
        // Jeito 2 (o oponente): levanta a dama, tira o peão e coloca a dama.
        esperar("LEDs pedem Dxd5") { leds == setOf("d8", "d5") }
        gestos("executa Dxd5 levantando a dama primeiro", "d8" to "", "d5" to "", "d5" to "q")
        esperar("LEDs apagam") { leds.isEmpty() }
        conferir("nenhum aviso no caminho") { eventos("placement_unrecognized") == 0 && eventos("engine_move_mismatch") == 0 }
        print("depois-das-capturas")
    }

    private val antesDaPromocao = listOf("a2a4", "b7b5", "a4b5", "a7a6", "b5a6", "c8b7", "a6b7", "b8c6")

    @Test
    fun promocaoADama() = simular(
        "lances-promocao-a-dama",
        chessnut = SimulatedChessnutBoard(placement = Posicoes.apos(antesDaPromocao)),
        sessaoSalva = ActiveGameSession(movesUci = antesDaPromocao),
    ) {
        abrirJogar()
        esperar("retoma no Chessnut") { !naTela && partidaAtiva && leds.isEmpty() }
        gestos("bxa8=D: tira a torre, levanta o peão, coloca uma dama", "a8" to "", "b7" to "", "a8" to "Q")
        esperar("entra bxa8=Q") { lances.getOrNull(8) == "bxa8=Q" }
        print("promoveu-a-dama")
    }

    @Test
    fun subpromocaoACavalo() = simular(
        "lances-subpromocao-a-cavalo",
        chessnut = SimulatedChessnutBoard(placement = Posicoes.apos(antesDaPromocao)),
        sessaoSalva = ActiveGameSession(movesUci = antesDaPromocao),
    ) {
        abrirJogar()
        esperar("retoma no Chessnut") { !naTela && partidaAtiva && leds.isEmpty() }
        gestos("bxa8=C: coloca um cavalo", "a8" to "", "b7" to "", "a8" to "N")
        esperar("entra bxa8=N") { lances.getOrNull(8) == "bxa8=N" }
    }
}

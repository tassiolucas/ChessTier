package app.chesstier.sim

import app.chesstier.game.PlayerColor

/*
 * Passos compostos dos roteiros com o Chessnut: começar uma partida nele, jogar um lance com a mão
 * e executar o lance do oponente que os LEDs pedem.
 */

/** Abre Jogar com o Chessnut na posição inicial e começa a partida nele. */
suspend fun Simulacao.comecarNoChessnut(cor: PlayerColor = PlayerColor.WHITE, livreContra: String? = null) {
    abrirJogar()
    esperar("o app vê o Chessnut na posição inicial") { disse("Já está na posição inicial") }
    if (livreContra != null) novaPartidaLivreContra(livreContra, cor) else novaPartida(cor)
    esperar("a partida começa no Chessnut") { partidaAtiva && !naTela }
}

/**
 * Joga um lance simples no Chessnut como a mão faz: levanta a peça e coloca no destino
 * (numa captura, a peça capturada sai junto). Promoção: o 5º caractere do UCI é a peça nova.
 * Roque e en passant têm roteiro próprio, com [Simulacao.gestos].
 */
suspend fun Simulacao.jogar(uci: String, descricao: String = "joga $uci") {
    val de = uci.substring(0, 2)
    val para = uci.substring(2, 4)
    val peca = pecaEm(de)
    val nova = uci.getOrNull(4)?.let { if (peca[0].isUpperCase()) it.uppercaseChar() else it.lowercaseChar() }?.toString() ?: peca
    if (pecaEm(para).isEmpty()) {
        gestos(descricao, de to "", para to nova)
    } else {
        // Captura: a mão tira a peça capturada, levanta a sua e coloca no lugar.
        gestos(descricao, para to "", de to "", para to nova)
    }
}

/** Espera os LEDs pedirem o lance do oponente e executa no Chessnut. */
suspend fun Simulacao.executarOponente(uci: String) {
    val de = uci.substring(0, 2)
    val para = uci.substring(2, 4)
    esperar("LEDs pedem o lance do oponente $de→$para") { leds == setOf(de, para) }
    jogar(uci, "executa o lance do oponente $uci")
    esperar("LEDs apagam com o lance do oponente feito") { leds.isEmpty() }
}

/** Peça que está agora na casa do Chessnut ("" = vazia). */
fun Simulacao.pecaEm(casa: String): String {
    val m = Posicoes.matriz(requireNotNull(posicaoNoChessnut) { "o Chessnut ainda não mandou posição" })
    return m[8 - casa[1].digitToInt()][casa[0] - 'a']
}

/** A posição inicial que o app deve pedir para [posicao]: a normal ou a girada, a mais perto (empate: normal). */
fun inicialMaisProxima(posicao: String): String {
    val normal = Posicoes.diferencas(posicao, Posicoes.INICIAL).size
    val girada = Posicoes.diferencas(posicao, Posicoes.INICIAL_GIRADA).size
    return if (girada < normal) Posicoes.INICIAL_GIRADA else Posicoes.INICIAL
}

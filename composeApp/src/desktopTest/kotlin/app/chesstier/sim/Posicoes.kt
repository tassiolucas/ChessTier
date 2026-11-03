package app.chesstier.sim

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.rotatePlacement180
import kotlin.random.Random

/** Posições prontas para os roteiros do simulador (no referencial do tabuleiro, brancas na fileira 1). */
object Posicoes {
    val INICIAL: String = ChessGame.STARTING_PLACEMENT

    /** A posição inicial com as pretas do lado do jogador (tabuleiro girado na mesa). */
    val INICIAL_GIRADA: String = rotatePlacement180(INICIAL)

    /** Como as peças ficam depois destes lances (UCI) a partir da posição inicial. */
    fun apos(vararg uci: String): String = apos(uci.toList())

    fun apos(lances: List<String>): String {
        val jogo = ChessGame()
        for (l in lances) {
            val lance = requireNotNull(Move.fromUci(l)) { "lance inválido: $l" }
            check(jogo.applyMove(lance)) { "lance ilegal no roteiro: $l" }
        }
        return jogo.placement
    }

    fun girar(posicao: String): String = rotatePlacement180(posicao)

    /** Casas em que [a] e [b] diferem. */
    fun diferencas(a: String, b: String): Set<String> {
        val ma = matriz(a)
        val mb = matriz(b)
        return buildSet {
            for (r in 0 until 8) for (f in 0 until 8) if (ma[r][f] != mb[r][f]) add("${'a' + f}${8 - r}")
        }
    }

    /** Peça em cada casa ("" = vazia), linha 0 = fileira 8. */
    fun matriz(posicao: String): List<List<String>> = posicao.split("/").map { linha ->
        buildList { for (c in linha) if (c.isDigit()) repeat(c.digitToInt()) { add("") } else add(c.toString()) }
    }

    fun deMatriz(m: List<List<String>>): String = m.joinToString("/") { linha ->
        buildString {
            var vazias = 0
            for (p in linha) {
                if (p.isEmpty()) vazias++ else { if (vazias > 0) append(vazias); vazias = 0; append(p) }
            }
            if (vazias > 0) append(vazias)
        }
    }

    /** Tipos de bagunça que acontecem na mesa. */
    enum class Bagunca { TROCADAS, FALTANDO, SOBRANDO, ESPALHADAS, VAZIO, MISTURA }

    /**
     * Uma bagunça reproduzível a partir da posição inicial: [semente] fixa, mesma posição sempre.
     * Nunca devolve a própria posição inicial (normal ou girada).
     */
    fun bagunca(tipo: Bagunca, semente: Int): String {
        val r = Random(semente)
        val m = matriz(INICIAL).map { it.toMutableList() }
        val ocupadas = { m.indices.flatMap { lin -> m[lin].indices.filter { m[lin][it].isNotEmpty() }.map { lin to it } } }
        val vazias = { m.indices.flatMap { lin -> m[lin].indices.filter { m[lin][it].isEmpty() }.map { lin to it } } }
        fun trocar() {
            val (a, b) = ocupadas().shuffled(r).take(2)
            val t = m[a.first][a.second]; m[a.first][a.second] = m[b.first][b.second]; m[b.first][b.second] = t
        }
        fun tirar() { val (l, c) = ocupadas().random(r); m[l][c] = "" }
        fun sobrar() { val (l, c) = vazias().random(r); m[l][c] = "PNBRQpnbrq"[r.nextInt(10)].toString() }
        fun espalhar() {
            val (l, c) = ocupadas().random(r); val p = m[l][c]; m[l][c] = ""
            val (l2, c2) = vazias().random(r); m[l2][c2] = p
        }
        when (tipo) {
            Bagunca.TROCADAS -> repeat(1 + r.nextInt(3)) { trocar() }
            Bagunca.FALTANDO -> repeat(1 + r.nextInt(4)) { tirar() }
            Bagunca.SOBRANDO -> repeat(1 + r.nextInt(2)) { sobrar() }
            Bagunca.ESPALHADAS -> repeat(3 + r.nextInt(10)) { espalhar() }
            Bagunca.VAZIO -> m.forEach { linha -> linha.indices.forEach { linha[it] = "" } }
            Bagunca.MISTURA -> repeat(2 + r.nextInt(6)) { listOf(::trocar, ::tirar, ::sobrar, ::espalhar).random(r)() }
        }
        val pos = deMatriz(m)
        return if (pos == INICIAL || pos == INICIAL_GIRADA) bagunca(tipo, semente + 1000) else pos
    }
}

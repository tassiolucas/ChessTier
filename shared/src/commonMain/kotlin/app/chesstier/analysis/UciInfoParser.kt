package app.chesstier.analysis

/** Uma linha `info` do UCI já interpretada. A avaliação está do ponto de vista das brancas. */
data class UciInfo(
    val multipv: Int,
    val depth: Int,
    val eval: Eval,
    /** `lowerbound`/`upperbound`: avaliação parcial, ignorada no resultado final. */
    val bound: Boolean,
    val pvUci: List<String>,
)

object UciInfoParser {
    /**
     * Interpreta `info depth 18 multipv 2 score cp -35 ... pv e7e5 g1f3`.
     * O UCI dá o score do ponto de vista de quem joga; [sideToMove] converte para as brancas.
     * Retorna null para linhas sem score ou sem pv (ex.: `info string`, `info currmove`).
     */
    fun parse(line: String, sideToMove: Side): UciInfo? {
        if (!line.startsWith("info ")) return null
        val tokens = line.trim().split(Regex("\\s+"))
        var depth = 0
        var multipv = 1
        var cp: Int? = null
        var mate: Int? = null
        var bound = false
        var pv: List<String> = emptyList()
        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> { depth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: 0; i++ }
                "multipv" -> { multipv = tokens.getOrNull(i + 1)?.toIntOrNull() ?: 1; i++ }
                "score" -> {
                    when (tokens.getOrNull(i + 1)) {
                        "cp" -> cp = tokens.getOrNull(i + 2)?.toIntOrNull()
                        "mate" -> mate = tokens.getOrNull(i + 2)?.toIntOrNull()
                    }
                    i += 2
                }
                "lowerbound", "upperbound" -> bound = true
                "pv" -> { pv = tokens.subList(i + 1, tokens.size); i = tokens.size }
            }
            i++
        }
        if ((cp == null && mate == null) || pv.isEmpty()) return null
        val stm = Eval(cp, mate)
        return UciInfo(multipv, depth, stm.forSide(sideToMove), bound, pv)
    }

    /** Guarda a última linha completa (sem bound) de cada multipv e monta a análise. */
    fun collect(fen: String, infos: List<UciInfo>): PositionAnalysis {
        val byPv = mutableMapOf<Int, UciInfo>()
        for (info in infos) if (!info.bound) byPv[info.multipv] = info
        val ordered = byPv.entries.sortedBy { it.key }.map { it.value }
        val lines = ordered.map { Line(it.eval, it.pvUci) }
        return PositionAnalysis(fen, lines, ordered.maxOfOrNull { it.depth } ?: 0)
    }
}

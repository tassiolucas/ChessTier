package app.chesstier.endgame

/** Resultado teórico de uma posição para **quem joga** (a vez), com jogo perfeito das duas partes. */
enum class EndgameOutcome { WIN, DRAW, LOSS }

/**
 * Veredito exato de um final. [dtz] é a distância até uma captura ou lance de peão que zera a regra dos 50 lances
 * (só informativo; pode faltar).
 */
data class EndgameVerdict(val outcome: EndgameOutcome, val dtz: Int? = null)

/**
 * Consulta de final teórico (tablebase). Quem não sabe responder devolve `null`: sem rede, posição com peças
 * demais, resposta inválida ou resposta lenta. O tutor, nesse caso, cai no motor.
 */
interface EndgameOracle {
    suspend fun probe(fen: String): EndgameVerdict?
}

/** Oráculo vazio: o app sem tablebase (ou offline por escolha). */
object NoEndgameOracle : EndgameOracle {
    override suspend fun probe(fen: String): EndgameVerdict? = null
}

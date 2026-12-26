package app.chesstier.analysis

/**
 * Motor só de análise, separado do oponente (o oponente pode ser a Maia, que não avalia).
 * O motor sobe sozinho na primeira [analyse] e é encerrado por [stop]. Implementações: Stockfish em processo próprio (Android) e [MaterialAnalysisEngine] (fallback).
 */
interface AnalysisEngine {
    val name: String
    suspend fun stop() {}

    /** Fila ou partida nova (takeback, nova partida): zera o limite de reinícios de um motor que travou. */
    fun newRound() {}
    /** Analisa [fen] com [multiPv] linhas por cerca de [movetimeMs]. */
    suspend fun analyse(fen: String, multiPv: Int = 3, movetimeMs: Long = 250): PositionAnalysis
}

/** Fábrica por plataforma: null quando não há binário (desktop sem STOCKFISH_PATH, iOS, testes). */
expect fun platformAnalysisEngine(): AnalysisEngine?

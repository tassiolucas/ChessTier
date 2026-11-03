package app.chesstier.analysis

/** iOS ainda não tem o Stockfish embutido: usa o [MaterialAnalysisEngine]. */
actual fun platformAnalysisEngine(): AnalysisEngine? = null

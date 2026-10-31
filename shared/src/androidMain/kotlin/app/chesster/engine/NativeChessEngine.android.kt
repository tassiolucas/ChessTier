package app.chesster.engine

/**
 * Android: empacote Stockfish/Lc0 em `assets/` e extraia para filesDir.
 * MVP delega ao [FallbackHumanEngine] até binários serem adicionados ao app.
 */
actual class NativeChessEngine actual constructor() : ChessEngine {
    private val fallback = FallbackHumanEngine()

    actual override suspend fun start(settings: EngineSettings) = fallback.start(settings)
    actual override suspend fun stop() = fallback.stop()
    actual override suspend fun bestMove(game: app.chesster.chess.ChessGame) = fallback.bestMove(game)
    actual override suspend fun analyse(game: app.chesster.chess.ChessGame, depth: Int) =
        fallback.analyse(game, depth)
}

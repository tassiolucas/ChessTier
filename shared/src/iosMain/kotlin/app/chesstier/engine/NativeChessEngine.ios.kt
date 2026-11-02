package app.chesstier.engine

/** iOS: incluir Lc0/Maia via XCFramework no futuro; MVP usa fallback humano. */
actual class NativeChessEngine actual constructor() : ChessEngine {
    private val fallback = FallbackHumanEngine()

    actual override suspend fun start(settings: EngineSettings) = fallback.start(settings)
    actual override suspend fun stop() = fallback.stop()
    actual override suspend fun bestMove(game: app.chesstier.chess.ChessGame) = fallback.bestMove(game)
    actual override suspend fun analyse(game: app.chesstier.chess.ChessGame, depth: Int) =
        fallback.analyse(game, depth)
}

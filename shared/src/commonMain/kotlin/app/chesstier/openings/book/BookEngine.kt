package app.chesstier.openings.book

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings

/** Plays from the opening book while it has an answer; outside the book the wrapped [inner] engine takes over. */
class BookEngine(
    private val inner: ChessEngine,
    private val tree: OpeningBookTree,
    private val studiedLine: String?,
) : ChessEngine {
    override fun setStatusListener(listener: (String) -> Unit) = inner.setStatusListener(listener)
    override suspend fun start(settings: EngineSettings) = inner.start(settings)
    override suspend fun stop() = inner.stop()
    override suspend fun bestMove(game: ChessGame): Move = tree.bookReply(game, studiedLine)?.move ?: inner.bestMove(game)
    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = inner.analyse(game, depth)
}

/** The book a free match is played with and the ficha being studied ([studiedLine], null = none): the bot follows it first. */
data class BookPlan(val tree: OpeningBookTree, val studiedLine: String? = null)

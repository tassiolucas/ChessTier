package app.chesstier.endgame

import app.chesstier.assets.AssetStore

/** Skeleton: always the fallback. */
class PackedTablebaseOracle(
    private val store: AssetStore,
    private val openPack: (dir: String) -> EndgameOracle?,
    private val fallback: EndgameOracle,
) : EndgameOracle {
    suspend fun prepare() = Unit
    override suspend fun probe(fen: String): EndgameVerdict? = fallback.probe(fen)
}

package app.chesstier.endgame

import app.chesstier.assets.AssetStore

/**
 * Offline tablebase from the downloaded "tablebase-34" pack (3 and 4 pieces), else [fallback] (the engine/online
 * oracle). [openPack] turns the pack directory into an oracle (null when it cannot be read).
 */
class PackedTablebaseOracle(
    private val store: AssetStore,
    private val openPack: (dir: String) -> EndgameOracle?,
    private val fallback: EndgameOracle,
) : EndgameOracle {
    private var opened: EndgameOracle? = null

    /** Starts (or resumes) the pack download; safe to call on every entry to Finais. */
    suspend fun prepare() { store.ensurePack(PACK_ID) }

    override suspend fun probe(fen: String): EndgameVerdict? {
        if (pieceCount(fen) > MAX_PIECES) return fallback.probe(fen)
        return (packOracle()?.probe(fen)) ?: fallback.probe(fen)
    }

    private fun packOracle(): EndgameOracle? {
        opened?.let { return it }
        val probe = store.cachedPath("$PACK_DIR/$PROBE_FILE") ?: return null
        return openPack(probe.substringBeforeLast('/'))?.also { opened = it }
    }

    private fun pieceCount(fen: String) = fen.substringBefore(' ').count { it.isLetter() }

    private companion object {
        const val PACK_ID = "tablebase-34"
        const val PACK_DIR = "v1/tablebase/syzygy-34"
        const val PROBE_FILE = "KRvK.rtbw" // a table that is always in the pack: its folder is the pack folder
        const val MAX_PIECES = 4
    }
}

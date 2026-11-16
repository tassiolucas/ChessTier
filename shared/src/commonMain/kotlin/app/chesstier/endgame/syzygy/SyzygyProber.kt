package app.chesstier.endgame.syzygy

import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.EndgameVerdict

/** Source of Syzygy table files by name (e.g. `KRvK.rtbw`); null when the pack is not on disk. */
fun interface TablebaseFiles {
    fun read(name: String): ByteArray?
}

/** Offline [EndgameOracle] that probes local Syzygy WDL files. Skeleton: answers nothing yet. */
class SyzygyProber(private val files: TablebaseFiles) : EndgameOracle {
    override suspend fun probe(fen: String): EndgameVerdict? = null
}

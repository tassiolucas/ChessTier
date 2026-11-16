package app.chesstier.endgame.syzygy

import app.chesstier.endgame.EndgameOracle

/** Offline prober over a pack folder, or null where the platform reads no local files (iOS for now). */
expect fun openSyzygyPack(dir: String): EndgameOracle?

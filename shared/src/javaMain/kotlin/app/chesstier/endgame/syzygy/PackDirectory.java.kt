package app.chesstier.endgame.syzygy

import app.chesstier.endgame.EndgameOracle
import java.io.File

actual fun openSyzygyPack(dir: String): EndgameOracle? =
    File(dir).takeIf { it.isDirectory }?.let { SyzygyProber(DirectoryTablebaseFiles(it)) }

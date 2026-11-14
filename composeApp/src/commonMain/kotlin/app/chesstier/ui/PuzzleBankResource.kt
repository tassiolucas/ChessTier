package app.chesstier.ui

import app.chesstier.puzzle.PuzzleBankLoader
import app.chesstier.resources.Res
import kotlinx.coroutines.Dispatchers
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Puzzle bank (Lichess, CC0) in `composeResources/files`; built by `tools/puzzles`. */
const val PUZZLES_PATH = "files/puzzles/puzzles.tsv"

/** Reads and parses the ~12k puzzles on `Dispatchers.Default`, never on Main; the facade starts it on `initialize()`. */
@OptIn(ExperimentalResourceApi::class)
fun createPuzzleBankLoader() = PuzzleBankLoader(
    read = { Res.readBytes(PUZZLES_PATH).decodeToString() },
    dispatcher = Dispatchers.Default,
)

package app.chesstier.ui

import app.chesstier.puzzle.LessonPack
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

/** Lesson position pack of one floor (`tools/puzzles/build_floors.py`); null if the floor has no pack or it is invalid. */
@OptIn(ExperimentalResourceApi::class)
suspend fun readLessonPack(floor: Int): LessonPack? = try {
    LessonPack.parse(Res.readBytes("files/lessons/floor-%02d.tsv".format(floor)).decodeToString())
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

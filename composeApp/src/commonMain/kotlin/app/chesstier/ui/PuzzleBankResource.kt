package app.chesstier.ui

import app.chesstier.academy.tactics.TacticsIndex
import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.PuzzleBankLoader
import app.chesstier.resources.Res
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Puzzle bank (Lichess, CC0) in `composeResources/files`; built by `tools/puzzles`. */
const val PUZZLES_PATH = "files/puzzles/puzzles.tsv"

/** Reads the ~12k puzzles on `Dispatchers.Default`, never on Main; the facade starts it on `initialize()`. The parse only splits columns (no moves replayed, AC-TRE-35). */
@OptIn(ExperimentalResourceApi::class)
fun createPuzzleBankLoader(dispatcher: CoroutineDispatcher = Dispatchers.Default) = PuzzleBankLoader(
    read = { Res.readBytes(PUZZLES_PATH).decodeToString() },
    dispatcher = dispatcher,
)

/** Lesson position pack of one floor (`tools/puzzles/build_floors.py`) plus its built endgames (`floor-NN-built.tsv`, optional); null if the floor has no pack or it is invalid. */
@OptIn(ExperimentalResourceApi::class)
suspend fun readLessonPack(floor: Int, onlyTheme: String? = null): LessonPack? {
    val tag = "files/lessons/floor-${floor.toString().padStart(2, '0')}"
    val main = readPack("$tag.tsv", onlyTheme) ?: return null
    return readPack("$tag-built.tsv", onlyTheme)?.let { main + it } ?: main
}

@OptIn(ExperimentalResourceApi::class)
private suspend fun readPack(path: String, onlyTheme: String?): LessonPack? = try {
    LessonPack.parse(Res.readBytes(path).decodeToString(), onlyTheme)
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

/** Light index of every lesson position (`tools/puzzles/build_tactics_index.py`); null if missing or invalid. */
@OptIn(ExperimentalResourceApi::class)
suspend fun readTacticsIndex(): TacticsIndex? = try {
    TacticsIndex.parse(Res.readBytes("files/lessons/tactics-index.tsv").decodeToString())
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

/** The positions of [entries] (all from one pack), read by offset: one file read, no scan of the other rows, no replay of the solution. */
@OptIn(ExperimentalResourceApi::class)
suspend fun readIndexedPositions(file: String, entries: List<TacticsIndex.Entry>): List<LessonPosition> = try {
    val pack = Res.readBytes("files/lessons/floor-$file.tsv")
    entries.mapNotNull { e -> TacticsIndex.rowAt(pack, e.offset)?.let(LessonPack::parseTrusted)?.takeIf { it.id == e.id } }
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    emptyList()
}

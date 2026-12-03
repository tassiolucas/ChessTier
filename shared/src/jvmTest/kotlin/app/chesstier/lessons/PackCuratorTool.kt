package app.chesstier.lessons

import app.chesstier.journey.Roster
import app.chesstier.puzzle.LessonPack
import java.io.File
import kotlin.test.Test

/**
 * Maintenance tool, a no-op unless CURATE_PACKS is set (AC-AUL-37). Run after `tools/puzzles/build_floors.py`:
 *   CURATE_PACKS=audit ./gradlew :shared:jvmTest --tests '*PackCuratorTool'   -> report in $CURATE_OUT (default /tmp/curate)
 *   CURATE_PACKS=write ./gradlew :shared:jvmTest --tests '*PackCuratorTool'   -> rewrites floors 2-12 (main and -built)
 * For every position and every stop theme its tags serve, [ThemeRules] decides; a tag that fails is dropped from the row,
 * and a row that no longer serves any stop of its floor leaves the pack. Then run tools/puzzles/build_tactics_index.py.
 */
class PackCuratorTool {
    private val dir = File("../composeApp/src/commonMain/composeResources/files/lessons")

    /** Titles Lichess has no tag for: the row gets the derived tag when it carries a source tag and passes the rule. */
    private val derived: Map<LessonTheme, Set<String>> = mapOf(
        LessonTheme.OVERLOADED_PIECE to setOf("deflection"), LessonTheme.DESPERADO to setOf("sacrifice"),
        LessonTheme.ANSWER_WITH_CHECK to setOf("defensiveMove"), LessonTheme.ROOK_PAWN_SEVENTH to setOf("rookEndgame")
    )

    private fun stopThemes(floor: Int): Set<LessonTheme> = TutorLessons.all
        .filter { t -> Roster.all.first { it.id == t.tutorId }.floor == floor }
        .flatMap { t -> t.lessons.mapNotNull { (it.kind as? LessonFormat.Puzzles)?.theme } }.toSet()

    @Test fun curate() {
        val mode = System.getenv("CURATE_PACKS") ?: return
        val out = File(System.getenv("CURATE_OUT") ?: "/tmp/curate").also { it.mkdirs() }
        val report = StringBuilder()
        for (floor in 2..12) {
            val themes = stopThemes(floor)
            val stat = themes.associateWith { intArrayOf(0, 0) }
            val kept = HashMap<String, Int>()
            for (suffix in listOf("", "-built")) {
                val f = File(dir, "floor-%02d$suffix.tsv".format(floor)).takeIf { it.exists() } ?: continue
                val lines = f.readText().lines()
                val outLines = ArrayList<String>(); outLines += lines.first()
                var dropped = 0
                for (line in lines.drop(1).filter { it.isNotBlank() }) {
                    val pos = LessonPack.parseTrusted(line) ?: run { outLines += line; return@run null } ?: continue
                    val cache = HashMap<LessonTheme, Boolean>()
                    fun passes(t: LessonTheme) = cache.getOrPut(t) {
                        ThemeRules.violation(t, pos.fen, pos.solution, pos.lead) == null
                    }
                    val cols = line.split('\t').toMutableList()
                    val tags = pos.themes.toMutableSet()
                    for ((t, src) in derived) if (t in themes && tags.any { it in src } && passes(t)) tags += t.lichess
                    val served = tags.filter { tag -> themes.any { tag in it.lichess } }
                    val survivors = served.filter { tag -> themes.filter { tag in it.lichess }.any { passes(it) } }
                    for (t in themes) if (t.lichess.any { it in tags } && derived[t] == null || derived[t] != null && tags.any { it in derived.getValue(t) }) { stat.getValue(t)[0]++; if (passes(t)) stat.getValue(t)[1]++ }
                    if (served.isNotEmpty() && survivors.isEmpty()) { dropped++; continue }
                    cols[4] = tags.filter { it !in served || it in survivors }.joinToString(" ")
                    outLines += cols.joinToString("\t")
                }
                report.append("floor $floor$suffix: dropped $dropped rows, kept ${outLines.size - 1}\n")
                if (mode == "write") f.writeText(outLines.joinToString("\n") + "\n")
            }
            for ((t, s) in stat.entries.sortedBy { it.key.name }) report.append("  $t rows=${s[0]} pass=${s[1]}\n")
        }
        File(out, "audit-$mode.txt").writeText(report.toString())
    }

    /** CURATE_PACKS=kpk: writes floor-04-built.tsv (opposition, key squares) and floor-05-built.tsv (distant opposition), each row proved by [KpkSolver]. */
    @Test fun generateKpkPositions() {
        if (System.getenv("CURATE_PACKS") != "kpk") return
        fun make(theme: LessonTheme, tag: String, prefix: String, floor: Int, count: Int, pawnRanks: IntRange, base: Int): List<String> {
            val rnd = kotlin.random.Random(theme.ordinal + 7)
            val perPawn = HashMap<Pair<Int, Int>, Int>()
            val rows = ArrayList<Triple<String, String, String>>()
            var tries = 0
            while (rows.size < count && tries++ < 400000) {
                val sqs = List(3) { rnd.nextInt(64) }.distinct()
                if (sqs.size < 3) continue
                val (wk, bk, p) = sqs
                val pr = p / 8; val pf = p % 8
                if (pr !in pawnRanks || pf == 0 || pf == 7) continue
                if (perPawn.getOrDefault(pf to pr, 0) >= 3) continue
                fun name(s: Int) = "${'a' + s % 8}${s / 8 + 1}"
                val board = Array(8) { CharArray(8) { '.' } }
                board[wk / 8][wk % 8] = 'K'; board[bk / 8][bk % 8] = 'k'; board[pr][pf] = 'P'
                val placement = (7 downTo 0).joinToString("/") { r -> board[r].joinToString("").replace(Regex("\\.+")) { it.value.length.toString() } }
                val fen = "$placement w - - 0 1"
                val g = runCatching { app.chesstier.chess.ChessGame.fromFen(fen) }.getOrNull() ?: continue
                if (g.inCheck() || kotlin.math.abs(wk % 8 - bk % 8) <= 1 && kotlin.math.abs(wk / 8 - bk / 8) <= 1) continue
                val win = KpkSolver.winningMoves(g) ?: continue
                if (win.size != 1) continue
                if (ThemeRules.violation(theme, fen, win) != null) continue
                perPawn.merge(pf to pr, 1, Int::plus)
                rows += Triple(fen, win.first(), name(p))
            }
            check(rows.size == count) { "$theme: only ${rows.size} of $count after $tries tries" }
            return rows.mapIndexed { i, (fen, mv, _) -> "$prefix-${i + 1}\t$fen\t$mv\t${base + i * (190 / count)}\t$tag\t0" }
        }
        if (!File(dir, "floor-04-built.tsv").exists()) {
        val f4 = make(LessonTheme.OPPOSITION, "opposition", "kpk-opp", 4, 16, 3..5, 1000) +
            make(LessonTheme.KEY_SQUARES, "keySquares", "kpk-key", 4, 16, 1..4, 1000)
        File(dir, "floor-04-built.tsv").writeText("#floor\t4\t1000\t1200\n" + f4.joinToString("\n") + "\n")
        }
        val f5 = make(LessonTheme.DISTANT_OPPOSITION, "distantOpposition", "kpk-dist", 5, 12, 2..5, 1200)
        File(dir, "floor-05-built.tsv").writeText("#floor\t5\t1200\t1400\n" + f5.joinToString("\n") + "\n")
    }
}

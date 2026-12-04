package app.chesstier.lessons

import app.chesstier.journey.Roster
import app.chesstier.puzzle.LessonPack
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-AUL-37 (issue #800, follow-up): the floor packs 2-12 only carry a theme tag on a position whose solution shows the
 * theme by chess rule ([ThemeRules]), so a stop never draws a position that merely has the label. A position whose every stop tag fails leaves the pack. [PackCuratorTool] applies exactly this rule to the files.
 */
class LessonPacksFollowThemeTest {
    private val dir = File("../composeApp/src/commonMain/composeResources/files/lessons")

    private fun stopThemes(floor: Int): Set<LessonTheme> = TutorLessons.all
        .filter { t -> Roster.all.first { it.id == t.tutorId }.floor == floor }
        .flatMap { t -> t.lessons.mapNotNull { (it.kind as? LessonFormat.Puzzles)?.theme } }.toSet()

    private fun rows(floor: Int) = listOf("", "-built").mapNotNull { suffix ->
        File(dir, "floor-%02d$suffix.tsv".format(floor)).takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }
    }.flatMap { it.positions }

    @Test fun noThemeTagOnAPositionThatDoesNotShowTheTheme() {
        val bad = ArrayList<String>()
        for (floor in 2..12) {
            val themes = stopThemes(floor)
            for (pos in rows(floor)) {
                val served = pos.themes.filter { tag -> themes.any { tag in it.lichess } }
                if (served.isEmpty()) continue // rows of other themes stay for the Academy (daily puzzle, Woodpecker)
                val cache = HashMap<LessonTheme, String?>()
                fun why(t: LessonTheme) = cache.getOrPut(t) { ThemeRules.violation(t, pos.fen, pos.solution, pos.lead) }
                for (tag in served) {
                    val users = themes.filter { tag in it.lichess }
                    if (users.any { why(it) != null }) bad += "floor $floor ${pos.id} [$tag]: " + users.filter { why(it) != null }.joinToString { "${it.name}: ${why(it)}" }
                }
            }
        }
        assertTrue(bad.isEmpty(), "${bad.size} tags that the rules do not confirm, e.g.:\n" + bad.take(12).joinToString("\n"))
    }

    @Test fun everyDerivedTitleHasItsOwnTagInThePack() {
        val missing = listOf(LessonTheme.OVERLOADED_PIECE, LessonTheme.DESPERADO, LessonTheme.ANSWER_WITH_CHECK, LessonTheme.ROOK_PAWN_SEVENTH,
            LessonTheme.OPPOSITION, LessonTheme.KEY_SQUARES, LessonTheme.DISTANT_OPPOSITION).filter { t ->
            val floor = TutorLessons.all.first { tl -> tl.lessons.any { (it.kind as? LessonFormat.Puzzles)?.theme == t } }.let { tl -> Roster.all.first { it.id == tl.tutorId }.floor }
            rows(floor).count { p -> p.themes.any { it in t.lichess } } < TutorLessons.all.flatMap { it.lessons }.mapNotNull { it.kind as? LessonFormat.Puzzles }.filter { it.theme == t }.sumOf { it.positions }
        }
        assertTrue(missing.isEmpty(), "titles without enough positions carrying their own tag: $missing")
    }
}

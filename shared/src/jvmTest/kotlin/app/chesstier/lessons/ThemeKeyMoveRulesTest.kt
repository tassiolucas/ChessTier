package app.chesstier.lessons

import app.chesstier.puzzle.LessonPack
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * AC-AUL-37 (issue #849): the tactical themes (fork, pin, skewer, discovered check) are judged on the key move of the
 * solution (the player's first), not on any later move. nzCJD (floor 2) is solved by Rd1-d8+ and Rxe8#: no fork.
 */
class ThemeKeyMoveRulesTest {
    private val dir = File("../composeApp/src/commonMain/composeResources/files/lessons")

    private fun floor2(id: String) = assertNotNull(
        LessonPack.parse(File(dir, "floor-02.tsv").readText())!!.positions.firstOrNull { it.id == id }, "$id is not in floor-02"
    )

    @Test fun `AC-AUL-37 nzCJD is not a fork because its key move attacks no two pieces`() {
        val p = floor2("nzCJD")
        assertNotNull(ThemeRules.violation(LessonTheme.FORK, p.fen, p.solution, p.lead))
    }

    @Test fun `AC-AUL-37 a real fork on the first move still passes`() {
        // Nc6+ checks the king on e7 and attacks the rook on a7.
        assertNull(ThemeRules.violation(LessonTheme.FORK, "8/r3k3/8/4N3/8/8/8/4K3 w - - 0 1", listOf("e5c6", "e7d7", "c6a7")))
    }

    @Test fun `AC-AUL-37 no floor pack carries a fork pin skewer or discovered check tag the key move does not show`() {
        val themes = listOf(LessonTheme.FORK, LessonTheme.PIN, LessonTheme.SKEWER, LessonTheme.DISCOVERED_CHECK)
        val bad = ArrayList<String>()
        for (floor in 2..12) for (suffix in listOf("", "-built")) {
            val f = File(dir, "floor-%02d$suffix.tsv".format(floor)).takeIf { it.exists() } ?: continue
            for (pos in LessonPack.parse(f.readText())!!.positions) for (t in themes) {
                if (pos.themes.none { it in t.lichess }) continue
                ThemeRules.violation(t, pos.fen, pos.solution, pos.lead)?.let { bad += "floor $floor ${pos.id} $t: $it" }
            }
        }
        assertTrue(bad.isEmpty(), "${bad.size} tags off the key move, e.g.\n" + bad.take(10).joinToString("\n"))
    }
}

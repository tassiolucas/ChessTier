package app.chesstier

import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import kotlin.test.Test
import kotlin.test.assertTrue

/** The map resolves neighborhood, theme and subject by key; a missing key would render the key itself. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class MapStringsTest {
    @Test
    fun everyRosterOpponentHasNeighborhoodThemeAndSubjectStrings() {
        val missing = Roster.all.flatMap { o ->
            listOf("neighborhood", "theme", "subject", "hint").map { "opponent_${o.id}_$it" }
        }.filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "missing opponent strings: $missing")
    }
}

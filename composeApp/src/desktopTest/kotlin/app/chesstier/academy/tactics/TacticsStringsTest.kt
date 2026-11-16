package app.chesstier.academy.tactics

import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every catalog theme must have a pt-BR name and definition in strings.xml (the screen falls back to the key otherwise). */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class TacticsStringsTest {
    @Test fun everyThemeHasANameAndADefinition() {
        val missing = TacticsCatalog.themes.flatMap { listOf("name", "def").map { part -> "academy_tactics_theme_${it.key}_$part" } }
            .filterNot { it in Res.allStringResources }
        assertEquals(emptyList(), missing)
    }
}

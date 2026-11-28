package app.chesstier.gate

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** The tabs of `docs/qa/mapa-de-telas.json`: which screens each of the parallel test classes renders. */
internal object GateGroups {
    val inicio = listOf("Início", "Colecionáveis")
    val jogoLivre = listOf("Jogo livre")
    val licoes = listOf("Lições")
    val academia = listOf("Academia")

    /** screen id -> tab, read from the map (the source of truth of the QA walk). */
    val tabOf: Map<String, String> by lazy {
        val json = File("../docs/qa/mapa-de-telas.json").readText()
        Regex("\"id\":\\s*\"([^\"]+)\"[^{}]*?\"aba\":\\s*\"([^\"]+)\"").findAll(json).associate { it.groupValues[1] to it.groupValues[2] }
    }
}

/**
 * Print gate (#gate-prints): renders the screens of the QA map in portrait 360x800, landscape 800x360 and font 1.3x, in their
 * relevant states, and fails on cut or ellipsized text, content under a bar or fixed button after scrolling to the end,
 * touch targets under 48dp and a print that differs from the approved one (golden). The gallery is
 * `build/reports/prints/index.html`. `LANDSCAPE`-style env filters: `PRINTS_ONLY=home,academy` limits the screens, `PRINTS_VP=retrato`.
 */
internal abstract class PrintGateBase(private val tabs: List<String>) {
    @Test
    fun printsOfTheTabsHaveNoLayoutDefectAndMatchTheGoldens() {
        val only = System.getenv("PRINTS_ONLY")?.split(',')?.filter { it.isNotBlank() }
        val viewports = System.getenv("PRINTS_VP")?.split(',')?.let { slugs -> Viewport.entries.filter { it.slug in slugs } } ?: Viewport.entries
        val results = buildList {
            for ((id, tab) in GateGroups.tabOf.filterValues { it in tabs }) {
                if (only != null && only.none { id.contains(it) }) continue
                for (screen in GateScreens.byId.getValue(id)) for (vp in viewports) add(PrintGate.run(screen, tab, vp))
            }
        }
        PrintGate.finish()
        val failed = results.filter { it.failed }
        val message = failed.joinToString("\n") { r ->
            r.key + ":\n" + (r.problems.map { "  - $it" } + listOfNotNull(r.golden, r.goldenEnd).filter { it.verdict in CaseResult.FAILING }.map { "  - golden: ${it.message}" }).joinToString("\n")
        }
        assertTrue(failed.isEmpty(), "${failed.size} de ${results.size} prints reprovados (galeria: composeApp/build/reports/prints/index.html):\n$message")
    }
}

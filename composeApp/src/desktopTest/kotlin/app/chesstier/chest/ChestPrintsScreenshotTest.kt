package app.chesstier.chest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.journey.JourneyProgress
import app.chesstier.navigation.Destination
import app.chesstier.ui.BottomBar
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.badge.CollectiblesScreen
import app.chesstier.ui.chest.ChestListScreen
import app.chesstier.ui.chest.ChestOpenCelebration
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** AC-TRE-31 e AC-LAY-19 (#977): prints do baú em build/screenshots/chest-prints, um por tela, estado e variante (retrato, paisagem, fonte 1,3, noite). */
class ChestPrintsScreenshotTest {
    private val out = File("build/screenshots/chest-prints").apply { mkdirs() }
    private fun item(id: String) = ChestCatalog.of(id)!!
    private fun opening(id: String, trigger: ChestTrigger, dup: Boolean = false) = item(id).let { ChestOpening(trigger, it, dup, if (dup) it.rarity.duplicateXp else 0) }
    private val journey = JourneyProgress(JourneyProgress.initialFloors())

    private class Variant(val label: String, val w: Int, val h: Int, val font: Float, val night: Boolean)

    private val variants = listOf(
        Variant("retrato", 360, 800, 1f, false), Variant("paisagem", 640, 360, 1f, false),
        Variant("fonte13", 360, 800, 1.3f, false), Variant("noite", 360, 800, 1f, true), Variant("noite-paisagem", 640, 360, 1f, true),
    )

    private fun shoot(name: String, tall: Int? = null, content: @Composable () -> Unit) {
        variants.forEach { v ->
            val scene = ImageComposeScene(v.w * 2, (if (v.h > v.w) tall ?: v.h else v.h) * 2, Density(2f, v.font)) {
                CompositionLocalProvider(LocalReduceMotion provides true) { ChessTierTheme(night = v.night) { PaperBackground { content() } } }
            }
            scene.render(0); scene.render(250_000_000L)
            val image = scene.render(1_000_000_000L)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            File(out, "$name-${v.label}.png").writeBytes(bytes)
        }
    }

    /** The tab as in the app: the content over the bottom bar of the main. */
    private fun withBar(content: @Composable () -> Unit): @Composable () -> Unit = {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { content() }
            BottomBar(Destination.Collectibles, {})
        }
    }

    @Test fun prints() {
        shoot("recompensa-epico") { ChestOpenCelebration(opening("pieces:igor", ChestTrigger.WORKOUT), {}) }
        shoot("recompensa-novo-comum-tabuleiro") { ChestOpenCelebration(opening("board:spatial", ChestTrigger.THREE_STARS), {}) }
        shoot("recompensa-retrato") { ChestOpenCelebration(opening("portrait:sarah", ChestTrigger.EXAM), {}) }
        shoot("recompensa-fala") { ChestOpenCelebration(opening("line:raffi:1", ChestTrigger.WORKOUT), {}) }
        shoot("recompensa-repetido", ) { ChestOpenCelebration(opening("board:spatial", ChestTrigger.THREE_STARS, dup = true), {}) }
        shoot("colecionaveis-cartao-vazio", tall = 1500, content = withBar { CollectiblesScreen(journey) })
        shoot("colecionaveis-cartao", tall = 1500, content = withBar { CollectiblesScreen(journey, chestOwned = setOf("pieces:igor", "board:spatial"), chestFresh = setOf("pieces:igor")) })
        shoot("lista-vazia", tall = 1400, content = withBar { ChestListScreen(emptySet(), emptySet(), {}, {}) })
        shoot("lista-com-itens", tall = 1400, content = withBar {
            ChestListScreen(setOf("pieces:igor", "board:spatial", "portrait:sarah", "line:raffi:1", "board:fantasy"), setOf("pieces:igor"), {}, {})
        })
    }
}

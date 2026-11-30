package app.chesstier.academy

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Renders 6b in day and night (build/screenshots) for review. */
class AcademyHomeScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean): ByteArray {
        val kv = app.chesstier.data.InMemoryKeyValueStore()
        val store = AcademyStore(kv)
        // Real areas over one in-memory store: Táticas progress comes from the themes solved, Aberturas total from the catalog.
        val areas = registeredAcademyAreas(kv)
        val openings = areas.filterIsInstance<app.chesstier.academy.openings.OpeningsArea>().single()
        val book = app.chesstier.academy.openings.FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText())!!
        openings.useCatalog(book)
        val reviews = app.chesstier.academy.openings.ReviewBook(kv)
        book.fichas.take(3).forEach { reviews.record(it.id, app.chesstier.academy.openings.Grade.PASS, 100) }
        app.chesstier.academy.tactics.TacticsStore(kv).save(
            app.chesstier.academy.tactics.TacticsState().withSolved("a", setOf("fork", "pin")).withSolved("b", setOf("fork", "skewer")),
        )
        store.record(openings, book.fichas.first().id, "Italiana · Treinar a linha", "Aberturas · treino da linha")
        val catalog = AcademyCatalog(areas)
        val state = catalog.home(1200, store)  // new player: recommended band is 0–400
        val density = 2f
        val scene = ImageComposeScene(width = (392 * density).toInt(), height = (760 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}) } }
        }
        var image = scene.render(0)
        for (frame in 1..10) { Thread.sleep(50); image.close(); image = scene.render(frame * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test fun academyHomeInDayAndNight() {
        val day = shoot("academy-home-day", night = false)
        val night = shoot("academy-home-night", night = true)
        assertTrue(day.isNotEmpty() && !day.contentEquals(night))
    }
}

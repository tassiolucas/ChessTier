package app.chesstier.startup

import app.chesstier.lessons.LessonLines
import app.chesstier.ui.lessons.loadLessonLines
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #707 (início a frio < 2 s no aparelho; sem id AC-… no livro): o catálogo da Sarah (~130 KB de JSON) era lido e parseado na
 * Main, dentro de um `LaunchedEffect` da primeira composição. Estes testes falham se a leitura ou o parse voltarem para o chamador.
 */
class LessonLinesOffMainTest {
    private val main = Executors.newSingleThreadExecutor { Thread(it, "fake-main") }.asCoroutineDispatcher()
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "lines-bg") }.asCoroutineDispatcher()
    private val json = """{"licoes":[{"id":"a","texto":"Olá"}]}"""

    @Test fun readsAndParsesOffTheCaller() = runBlocking {
        val threads = mutableListOf<String>()
        val lines = withContext(main) {
            loadLessonLines("sarah", worker) { threads += Thread.currentThread().name.substringBefore(" @"); json.encodeToByteArray() }
        }
        assertEquals(listOf("lines-bg"), threads, "read ran on the caller (Main)")
        assertEquals("Olá", lines.all["a"])
    }

    @Test fun unreadableFileGivesEmpty() = runBlocking {
        assertEquals(LessonLines.EMPTY, loadLessonLines("sarah", worker) { error("sem arquivo") })
    }

    @Test fun theComposableDoesNotParseInsideTheEffect() {
        val src = java.io.File("src/commonMain/kotlin/app/chesstier/ui/lessons/LessonVoice.kt").readText()
        val body = src.substringAfter("fun rememberLessonLines").substringBefore("internal suspend fun loadLessonLines")
        assertTrue(!body.contains("LessonLines.parse"), "parse back inside the composable effect (Main)")
        assertTrue(body.contains("loadLessonLines("))
    }
}

package app.chesstier

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The scripted start (deep link, `skipWelcome`) must exist only in the debug build. */
class DebugLaunchReleaseGuardTest {
    private val markers = listOf("chesstier-debug", "skipWelcome")
    private val src = File("src")

    private fun productionFiles(root: File): List<File> =
        root.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml") }
            .filter { f -> f.invariantSeparatorsPath.split('/').none { it.endsWith("Test") || it == "androidDebug" || it == "debug" } }
            .toList()

    @Test
    fun `only the debug source sets know the deep link scheme`() {
        val offenders = (productionFiles(src) + productionFiles(File("../shared/src")))
            .filter { f -> f.readText().contains("chesstier-debug") }
        assertEquals(emptyList(), offenders.map { it.path })
    }

    @Test
    fun `the main and release manifests have no debug deep link`() {
        listOf("androidMain", "release").map { File(src, "$it/AndroidManifest.xml") }.filter { it.exists() }
            .forEach { assertTrue(markers.none { m -> it.readText().contains(m) }, it.path) }
    }

    @Test
    fun `the release source set ignores every launch intent`() {
        val stub = File(src, "androidRelease/kotlin/app/chesstier/DebugLaunch.kt").readText()
        assertTrue("= null" in stub && "LaunchTarget" !in stub, "release stub must return null and not resolve targets")
    }

    @Test
    fun `the debug manifest declares the deep link`() {
        assertTrue("chesstier-debug" in File(src, "debug/AndroidManifest.xml").readText())
    }
}

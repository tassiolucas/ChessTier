package app.chesstier

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-DEV-04: the Dev Mode key (`chesstier.devMode`) reaches the AAB only through the Play internal workflow.
 * Any other workflow (and any production workflow, if one is ever added) must not pass it, and the default stays off.
 */
class DevModeWorkflowGuardTest {
    private val key = "chesstier.devMode"
    private val root = File("..")
    private val workflows = File(root, ".github/workflows").listFiles { f -> f.extension in setOf("yml", "yaml") }!!.sortedBy { it.name }

    @Test
    fun `AC-DEV-04 only play-internal passes the Dev Mode key`() {
        assertEquals(listOf("play-internal.yml"), workflows.filter { key in it.readText() }.map { it.name })
    }

    @Test
    fun `AC-DEV-04 play-internal turns the key on in the bundle step`() {
        val bundle = File(root, ".github/workflows/play-internal.yml").readLines().filter { "bundleRelease" in it && !it.trimStart().startsWith("#") }
        assertTrue(bundle.isNotEmpty() && bundle.all { "-P$key=true" in it }, "bundleRelease lines: $bundle")
    }

    @Test
    fun `AC-DEV-04 a production workflow never carries the key`() {
        // Any workflow that publishes to the production (or beta/alpha) track, or is named for production, is off limits.
        val production = workflows.filter { f ->
            val text = f.readText()
            Regex("""track:\s*['"]?(production|beta|alpha)""").containsMatchIn(text) || Regex("prod", RegexOption.IGNORE_CASE).containsMatchIn(f.name)
        }
        assertEquals(emptyList(), production.filter { key in it.readText() }.map { it.name })
    }

    @Test
    fun `AC-DEV-04 the key is off by default and not forced on by any properties file`() {
        listOf("gradle.properties", "composeApp/gradle.properties").map { File(root, it) }.filter { it.exists() }
            .forEach { assertTrue(Regex("""$key\s*=\s*true""").find(it.readText()) == null, "${it.path} turns the key on") }
        val gradle = File("build.gradle.kts").readText()
        assertTrue("""buildConfigField("boolean", "DEV_MODE", "${'$'}devModeBuild")""" in gradle)
        assertTrue(Regex("""findProperty\("chesstier\.devMode"\)""").containsMatchIn(gradle) && "== \"true\"" in gradle, "default must be false unless the property is exactly true")
    }
}

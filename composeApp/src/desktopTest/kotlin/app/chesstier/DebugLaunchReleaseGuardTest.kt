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

    /** Files outside the debug source sets that mention [marker], as paths relative to the repo (test sources excluded). */
    private fun mentions(marker: String): List<String> =
        (productionFiles(src) + productionFiles(File("../shared/src")))
            .filter { it.readText().contains(marker) }
            .map { it.invariantSeparatorsPath.removePrefix("../").let { p -> if (p.startsWith("src/")) "composeApp/$p" else p } }
            .sorted()

    @Test
    fun `the seed and the launch actions exist only in the debug source sets and their inert shared types`() {
        // DebugSeed lives in shared (so it is unit tested); nothing else in production code may know it.
        assertEquals(listOf("shared/src/commonMain/kotlin/app/chesstier/qa/DebugSeed.kt"), mentions("DebugSeed"))
        // The seed runs only through debugSeedFrom: the activity calls it, the release stub does nothing.
        assertEquals(
            listOf("composeApp/src/androidMain/kotlin/app/chesstier/MainActivity.kt", "composeApp/src/androidRelease/kotlin/app/chesstier/DebugLaunch.kt"),
            mentions("debugSeedFrom"),
        )
        assertEquals(
            listOf("shared/src/commonMain/kotlin/app/chesstier/qa/DebugSeed.kt"),
            mentions("debugFreeMatch"),
        )
    }

    // AC-DEV-03: o atalho `fen=startpos` só existe no resolvedor inerte (shared) e no código debug; o stub de release nem o conhece.
    @Test
    fun `the startpos shortcut is known only to the launch resolver and the debug source set`() {
        assertEquals(listOf("shared/src/commonMain/kotlin/app/chesstier/navigation/LaunchTarget.kt"), mentions("startpos"))
        assertTrue("startpos" !in File(src, "androidRelease/kotlin/app/chesstier/DebugLaunch.kt").readText())
    }

    @Test
    fun `the release stub neither seeds nor resolves anything`() {
        val stub = File(src, "androidRelease/kotlin/app/chesstier/DebugLaunch.kt").readText()
        listOf("DebugSeed", "SharedPreferencesStore", "debugFreeMatch", "LaunchAction", "runBlocking").forEach {
            assertTrue(it !in stub, "release stub must not use $it")
        }
        assertTrue("debugSeedFrom(context: Context, intent: Intent?) = Unit" in stub, "release seed must be a no-op")
    }

    @Test
    fun `no release-visible manifest declares the seed host`() {
        listOf("androidMain", "release").map { File(src, "$it/AndroidManifest.xml") }.filter { it.exists() }
            .forEach { assertTrue("seed" !in it.readText() || "chesstier-debug" !in it.readText(), it.path) }
        assertTrue("android:host=\"seed\"" in File(src, "debug/AndroidManifest.xml").readText())
    }

    /** AC-DEV-03: o parâmetro `mastered` e o código que o aplica não existem fora do DebugSeed (debug). */
    @Test
    fun `the mastered seed key exists only in the inert seed type_ACDEV03`() {
        val offenders = (productionFiles(src) + productionFiles(File("../shared/src")))
            .filter { it.readText().contains("\"mastered\"") }.map { it.invariantSeparatorsPath.removePrefix("../") }
        assertEquals(listOf("shared/src/commonMain/kotlin/app/chesstier/qa/DebugSeed.kt"), offenders)
    }

    /** AC-LAY-01: o atalho `fala=` (fala longa / momento de ensino forçados) fica fora do release: o tipo é inerte, o stub não o conhece. */
    @Test
    fun `the forced speech shortcut is known only to the inert type, the launcher and the debug source set`() {
        assertEquals(
            listOf(
                "shared/src/commonMain/kotlin/app/chesstier/TrainingFacade.kt",
                "shared/src/commonMain/kotlin/app/chesstier/navigation/LaunchTarget.kt",
                "shared/src/commonMain/kotlin/app/chesstier/qa/DebugSeed.kt",
            ),
            mentions("DebugFreeSpeech"),
        )
        // VoiceTrace.FALA = "fala" é o nome de um campo do log de voz (AC-VOZ-05), não o atalho de debug: a lista o reconhece.
        assertEquals(
            listOf("shared/src/commonMain/kotlin/app/chesstier/qa/DebugSeed.kt", "shared/src/commonMain/kotlin/app/chesstier/speech/VoiceTrace.kt"),
            mentions("\"fala\""),
        )
        val stub = File(src, "androidRelease/kotlin/app/chesstier/DebugLaunch.kt").readText()
        assertTrue("fala" !in stub && "DebugFreeSpeech" !in stub, "release stub must not know the forced speech")
        assertTrue("\"fala\"" in File(src, "androidDebug/kotlin/app/chesstier/DebugLaunch.kt").readText())
    }

    /** AC-DEV-05 (#895): o link `chesstier-debug://challenge` existe só no manifesto e no código debug; o release não o declara nem o resolve. */
    @Test
    fun `the challenge deep link exists only in the debug source set_ACDEV05`() {
        assertTrue("android:host=\"challenge\"" in File(src, "debug/AndroidManifest.xml").readText())
        listOf("androidMain", "release").map { File(src, "$it/AndroidManifest.xml") }.filter { it.exists() }
            .forEach { assertTrue("challenge" !in it.readText(), "${it.path} must not declare the challenge host") }
        val stub = File(src, "androidRelease/kotlin/app/chesstier/DebugLaunch.kt").readText()
        assertTrue("challenge" !in stub.lowercase() && "CHALLENGE_HOST" !in stub, "release stub must not know the challenge link")
        // Só o código debug lê o host; o resto de produção só conhece o tipo inerte (LaunchTarget/ação/semente).
        assertEquals(listOf("composeApp/src/androidDebug/kotlin/app/chesstier/DebugLaunch.kt"), allMentions("CHALLENGE_HOST").filter { "/androidDebug/" in it })
        assertEquals(
            listOf("shared/src/commonMain/kotlin/app/chesstier/navigation/LaunchTarget.kt"),
            mentions("CHALLENGE_HOST"),
        )
        assertEquals(listOf("shared/src/commonMain/kotlin/app/chesstier/qa/DebugSeed.kt"), mentions("forChallenge").filter { it.endsWith("DebugSeed.kt") })
    }

    private fun allMentions(marker: String): List<String> =
        File("..").walkTopDown().onEnter { it.name != "build" && it.name != ".git" && it.name != ".gradle" }
            .filter { it.isFile && it.extension == "kt" && it.readText().contains(marker) }
            .map { it.invariantSeparatorsPath.removePrefix("../").let { p -> if (p.startsWith("src/")) "composeApp/$p" else p } }.sorted().toList()
}

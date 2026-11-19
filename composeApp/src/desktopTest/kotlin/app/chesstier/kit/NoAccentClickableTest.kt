package app.chesstier.kit

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * #482/#479 guard, app-wide: nothing `clickable` may be filled with the orange `accent`.
 * Source-level on purpose: a declaration (function) that both paints an accent background and makes
 * something clickable is a violation, wherever it lives. The accent stays for non-interactive marks
 * (progress fill, map stop, tags); a genuine exception must move the paint out of the clickable's function.
 */
class NoAccentClickableTest {
    private val root = File("src/commonMain/kotlin")
    private val accentFill = Regex("""\bbackground\s*\([^)]*\baccent\b|\bcontainerColor\s*=\s*[^,)\n]*\baccent\b|\bcolor\s*=\s*[^,)\n]*\.accent\b[^)]*\)\s*\.clickable""")
    private val clickable = Regex("""\bclickable\s*[({]|\.clickable\b|\bonClick\s*=""")

    /** Splits a file into declaration blocks at each `fun` keyword, so one block ≈ one function body. */
    internal fun blocks(src: String): List<String> =
        src.split(Regex("""(?m)^\s*(?:@Composable\s+)?(?:private |internal |public |inline )*fun """)).drop(1)

    internal fun offenders(files: Sequence<File>): List<String> = files.filter { it.extension == "kt" }.flatMap { f ->
        blocks(f.readText()).filter { accentFill.containsMatchIn(it) && clickable.containsMatchIn(it) }
            .map { "${f.name}: ${it.lineSequence().first().take(60)}" }
    }.toList()

    @Test
    fun noClickableIsFilledWithAccentAnywhereInTheApp() {
        val found = offenders(root.walkTopDown())
        assertTrue(found.isEmpty(), "clickable with accent fill (orange button is banned): $found")
    }

    @Test
    fun detectorFlagsAnAccentClickable() {
        val bad = """
            @Composable fun Orange() { Box(Modifier.background(ChessTier.colors.accent).clickable { go() }) }
            @Composable fun OrangeButton() { Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = c.accent)) {} }
        """.trimIndent()
        val dir = kotlin.io.path.createTempDirectory("accent-guard").toFile()
        try {
            val f = File(dir, "Bad.kt").apply { writeText(bad) }
            assertTrue(offenders(sequenceOf(f)).size == 2, "detector must flag both shapes")
            val ok = File(dir, "Ok.kt").apply { writeText("@Composable fun Bar() { Box(Modifier.background(c.accent)) }\n@Composable fun Btn() { Box(Modifier.clickable { }) }") }
            assertTrue(offenders(sequenceOf(ok)).isEmpty(), "separate functions are not a violation")
        } finally {
            dir.deleteRecursively()
        }
    }
}

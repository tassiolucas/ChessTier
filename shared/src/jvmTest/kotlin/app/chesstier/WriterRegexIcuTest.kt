package app.chesstier

import app.chesstier.coach.writer.SlotSyntax
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #596: o ICU do Android recusa `}` (e `{` fora de quantificador) sem escape fora de classe, que a JVM aceita;
 * o `Regex` do redator quebrava ao carregar a companion (ExceptionInInitializerError, "Falha no redator").
 * A JVM não reproduz isso, então este teste lê os fontes do pacote do redator, extrai cada literal
 * `Regex(...)` (o mesmo texto que o app compila) e aplica a regra do ICU, além de compilar na JVM.
 */
class WriterRegexIcuTest {
    private val dir = File("src/commonMain/kotlin/app/chesstier/coach/writer")

    private val literal = Regex("""Regex\(\s*(?:${"\"\"\""}(.*?)${"\"\"\""}|"((?:[^"\\]|\\.)*)")""", RegexOption.DOT_MATCHES_ALL)

    private fun patterns(): List<Pair<String, String>> = dir.listFiles { f -> f.extension == "kt" }!!.sortedBy { it.name }.flatMap { f ->
        literal.findAll(f.readText()).map { m ->
            val raw = m.groups[1]?.value ?: m.groups[2]!!.value.replace("\\\\", "\u0000").replace("\\\"", "\"").replace("\u0000", "\\")
            f.name to raw
        }.toList()
    }

    /** Problemas que o ICU rejeita (U_REGEX_RULE_SYNTAX) e a JVM tolera. */
    private fun icuProblems(p: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        var inClass = 0
        while (i < p.length) {
            val c = p[i]
            when {
                c == '\\' -> {
                    // \p{..}, \P{..}, \N{..}, \x{..}: consome o bloco entre chaves; senão pula só o caractere escapado
                    i = if (p.getOrNull(i + 1) in listOf('p', 'P', 'N', 'x') && p.getOrNull(i + 2) == '{') {
                        p.indexOf('}', i).takeIf { it >= 0 } ?: p.length
                    } else i + 1
                }
                inClass > 0 && c == '[' -> inClass++
                inClass > 0 && c == ']' -> inClass--
                inClass > 0 -> {}
                c == '[' -> inClass = 1
                c == '{' -> {
                    val q = Regex("""\{\d+(,\d*)?}""").matchAt(p, i)
                    if (q == null) out += "'{' sem escape fora de quantificador em $i" else i += q.value.length - 1
                }
                c == '}' -> out += "'}' sem escape em $i"
            }
            i++
        }
        return out
    }

    @Test
    fun `o extrator acha as regex do redator`() {
        val found = patterns()
        assertTrue(found.size >= 10, "esperava varias regex no pacote do redator, achei ${found.size}")
        assertTrue(found.any { it.second.contains("nome") }, "TRAILING/LEADING_VOCATIVE devem estar na lista")
    }

    @Test
    fun `toda regex do redator compila na JVM e e valida no ICU do Android`() {
        val bad = patterns().flatMap { (file, p) ->
            runCatching { Regex(p) }.exceptionOrNull()?.let { listOf("$file: /$p/ JVM: ${it.message}") }.orEmpty() +
                icuProblems(p).map { "$file: /$p/ ICU: $it" }
        }
        assertEquals(emptyList(), bad, "regex que quebram no Android:\n" + bad.joinToString("\n"))
    }

    @Test
    fun `o lint reconhece o que o ICU recusa e o que aceita`() {
        assertTrue(icuProblems("""\{nome}""").isNotEmpty())
        assertTrue(icuProblems("""\{nome\}""").isEmpty())
        assertTrue(icuProblems("""[^{}|]+""").isEmpty())
        assertTrue(icuProblems("""a{2,3}\p{L}{1,}(?![\p{L}\p{N}])""").isEmpty())
        assertTrue(icuProblems("""\{a}""").isNotEmpty())
        assertTrue(icuProblems("""^\p{L}+\P{N}""").isEmpty())
    }

    @Test
    fun `os espacos continuam sendo achados com a regex escapada`() {
        val m = SlotSyntax.TOKEN.findAll("Oi {nome}, obrigad{g:a|o} {peca2_art}").map { it.value }.toList()
        assertEquals(listOf("{nome}", "{g:a|o}", "{peca2_art}"), m)
    }
}

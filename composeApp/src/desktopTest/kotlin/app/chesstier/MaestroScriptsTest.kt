package app.chesstier

import app.chesstier.navigation.LaunchTarget
import app.chesstier.qa.DebugSeed
import java.io.File
import java.net.URLDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Os roteiros `.maestro/` (livro de aceite, #678): o QA reprovou `assertVisible ".*"`, que passa com a tela vazia.
 * Cada roteiro tem de afirmar texto concreto, abrir um atalho que existe e ter prints com nome estável.
 */
class MaestroScriptsTest {
    private val scripts = File("../.maestro").listFiles { f -> f.extension == "yaml" }.orEmpty().sortedBy { it.name }
    private val seedKeys = DebugSeed.KEYS

    private fun steps(f: File) = f.readLines().filter { !it.trimStart().startsWith("#") }

    @Test
    fun `the five scripts of the acceptance book exist`() {
        assertEquals(
            listOf("jogo-livre-revisao", "licao-11-partida", "paisagem-fonte13", "primeiros-passos", "puzzle-1"),
            scripts.map { it.nameWithoutExtension },
        )
    }

    @Test
    fun `no script asserts a wildcard that an empty screen satisfies`() {
        scripts.forEach { f ->
            steps(f).forEach { line ->
                val text = Regex("""(visible|assertVisible|text):\s*"(.*)"""").find(line)?.groupValues?.get(2) ?: return@forEach
                assertTrue(text.replace(".*", "").replace(".+", "").isNotBlank(), "${f.name}: afirmação vazia de conteúdo: $line")
            }
        }
    }

    @Test
    fun `every script waits for or asserts concrete text and takes uniquely named prints`() {
        scripts.forEach { f ->
            val body = steps(f)
            assertTrue(body.any { it.contains("assertVisible") || Regex("""visible:\s*"[^"]*\S""").containsMatchIn(it) }, "${f.name}: sem afirmação de tela")
            val prints = body.mapNotNull { Regex("""takeScreenshot:\s*(\S+)""").find(it)?.groupValues?.get(1) }
            assertTrue(prints.size >= 2, "${f.name}: poucos prints")
            assertEquals(prints.distinct(), prints, "${f.name}: nomes repetidos")
            prints.forEach { assertTrue(it.startsWith(f.nameWithoutExtension.substringBefore("-")), "${f.name}: nome fora do padrão: $it") }
        }
    }

    @Test
    fun `every opened link is a shortcut the app resolves, with a seed that parses`() {
        scripts.forEach { f ->
            val links = steps(f).mapNotNull { Regex("""openLink:\s*chesstier-debug://open/(\S+)""").find(it)?.groupValues?.get(1) }
            assertTrue(links.isNotEmpty(), "${f.name}: sem openLink")
            links.forEach { link ->
                val target = link.substringBefore('?')
                val params = link.substringAfter('?', "").split('&').filter { it.isNotEmpty() }
                    .associate { kv -> kv.substringBefore('=') to URLDecoder.decode(kv.substringAfter('=', ""), "UTF-8") }
                assertNotNull(LaunchTarget.resolve(target), "${f.name}: alvo desconhecido: $target")
                assertNotNull(DebugSeed.parse(params.filterKeys { it in seedKeys }), "${f.name}: semente inválida em $link")
            }
        }
    }

    @Test
    fun `screens that open on a match dismiss or avoid the first match dialog`() {
        listOf("licao-11-partida", "jogo-livre-revisao").forEach { n ->
            val text = File("../.maestro/$n.yaml").readText()
            assertTrue("games=" in text && "Primeira partida" in text, "$n: diálogo 'Primeira partida' sem tratamento")
        }
    }

    @Test
    fun `the landscape script scrolls each key element in whole`() {
        val text = File("../.maestro/paisagem-fonte13.yaml").readText()
        assertTrue(Regex("visibilityPercentage: 100").findAll(text).count() >= 3, "paisagem-fonte13 deve rolar até o elemento inteiro")
    }

    @Test
    fun `the puzzle script solves the first position and taps the next one during the speech`() {
        val text = File("../.maestro/puzzle-1.yaml").readText()
        assertTrue("solve=1" in text)
        assertTrue(Regex("""visible:\s*"Próxima posição"""").containsMatchIn(text) && "tapOn: \"Próxima posição\"" in text)
        assertTrue(Regex("""Posição 2 de""").containsMatchIn(text), "tem de provar que a segunda posição abriu")
    }
}

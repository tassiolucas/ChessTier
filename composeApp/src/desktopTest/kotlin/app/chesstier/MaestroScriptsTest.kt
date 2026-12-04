package app.chesstier

import app.chesstier.navigation.LaunchTarget
import app.chesstier.qa.DebugSeed
import app.chesstier.qa.debugFreeMatch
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
    fun `the scripts of the acceptance book exist`() {
        assertEquals(
            listOf(
                "ac-jog-01", "ac-jog-07", "ac-rev-02", "ac-voz-01", "ac-voz-03", "ac-voz-04", "ac-voz-05-sem-corte", "ac-voz-05",
                "ac-voz-06", "ac-voz-07-aberturas", "ac-voz-07", "ac-voz-08", "ac-voz-11", "ac-voz-12", "ac-voz-13-erro-grave", "ac-voz-13-sequencia",
                "jogo-livre-revisao", "licao-11-partida", "paisagem-fonte13", "paisagem-jogo-livre", "primeiros-passos", "puzzle-1", "revisao-partida-limpa", "revisao-vitoria-rapida",
            ),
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
        // A lista de lições não rola mais por swipes: abre numa ponta com `scroll=top|bottom` (ver o teste AC-LAY-01 abaixo); as demais telas rolam até o elemento inteiro.
        assertTrue(Regex("visibilityPercentage: 100").findAll(text).count() >= 2, "paisagem-fonte13 deve rolar até o elemento inteiro")
    }

    @Test
    fun `the puzzle script solves the first position and taps the next one during the speech`() {
        val text = File("../.maestro/puzzle-1.yaml").readText()
        assertTrue("solve=1" in text)
        assertTrue(Regex("""visible:\s*"Próxima posição"""").containsMatchIn(text) && "tapOn: \"Próxima posição\"" in text)
        assertTrue(Regex("""Posição 2 de""").containsMatchIn(text), "tem de provar que a segunda posição abriu")
    }

    // Reteste #678: asserts têm de existir na tela real. Cabeçalho da partida da lição = match_plate "ANDAR 1 · SARAH".
    @Test
    fun `lesson match script asserts the real header and not a LIÇÃO 11 title`() {
        val text = File("../.maestro/licao-11-partida.yaml").readLines().filter { !it.trimStart().startsWith("#") }.joinToString("\n")
        assertTrue("ANDAR 1 · SARAH" in text)
        assertTrue("LIÇÃO 11" !in text, "a tela não mostra 'LIÇÃO 11' no cabeçalho")
    }

    // O cartão "Primeiros passos" é o último da lista: sem rolar, não está na hierarquia.
    @Test
    fun `scripts only look for the first steps card on the lesson list after scrolling to it`() {
        listOf("primeiros-passos", "paisagem-fonte13").forEach { n ->
            val lines = File("../.maestro/$n.yaml").readLines().filter { !it.trimStart().startsWith("#") }
            val listStart = lines.indexOfFirst { "ANDAR 1 · ELO 0–400" in it }
            assertTrue(listStart >= 0, "$n: espera o cabeçalho da lista de 15 lições (TutorLessons) antes de procurar o cartão")
            val after = lines.drop(listStart + 1)
            // `scroll=bottom` (QA #782) abre a lista já no fim, onde o cartão está: dispensa o scrollUntilVisible.
            val atBottom = after.indexOfFirst { it.contains("open/lessons/trail") && "scroll=bottom" in it }
            val scroll = after.indexOfFirst { "scrollUntilVisible" in it }
            val firstSteps = after.indexOfFirst { it.contains("\"Primeiros passos\"") && ("text:" in it || "visible:" in it) }
            if (atBottom >= 0) assertTrue(atBottom in 0 until firstSteps, "$n: 'Primeiros passos' só depois de abrir a lista com scroll=bottom")
            else {
                assertTrue(scroll in 0 until firstSteps, "$n: 'Primeiros passos' na lista exige scrollUntilVisible antes")
                assertTrue(after.none { it.trim() == "- assertVisible: \"Primeiros passos\"" }, "$n: assertVisible direto na lista (fora da tela)")
            }
        }
    }

    // Reteste 3 #678: `open/lessons` abre a torre de 12 andares ("Rua dos Gatos"), onde o cartão não existe.
    @Test
    fun `scripts reach the 15 lessons list and never wait for the tower there`() {
        listOf("primeiros-passos", "paisagem-fonte13").forEach { n ->
            val text = File("../.maestro/$n.yaml").readLines().filter { !it.trimStart().startsWith("#") }.joinToString("\n")
            assertTrue("Rua dos Gatos" !in text, "$n: 'Rua dos Gatos' é a torre, não a lista de 15 lições")
            assertTrue(Regex("""open/lessons\?""").containsMatchIn(text).not(), "$n: open/lessons cai na torre; use lessons/trail ou lessons/first-steps")
        }
    }

    // Reteste 3 #678: o Maestro zera user_rotation no clearState/stopApp; a paisagem tem de ser pedida no roteiro depois de cada openLink.
    @Test
    fun `landscape script sets the orientation after every openLink`() {
        scripts.filter { it.name.startsWith("paisagem-") }.forEach { f ->
            val lines = steps(f).map { it.trim() }
            val opens = lines.indices.filter { lines[it].startsWith("- openLink:") }
            assertTrue(opens.isNotEmpty() && (f.name != "paisagem-fonte13.yaml" || opens.size >= 5))
            opens.forEach { i ->
                assertTrue(lines.getOrNull(i + 1) == "- setOrientation: LANDSCAPE_LEFT", "${f.name}: falta setOrientation LANDSCAPE_LEFT logo depois da linha ${i + 1}")
            }
        }
    }

    // Reteste 4 #678 (sem id AC-…: o livro docs/aceite não existe no checkout): com completed>0 a lista de 15 lições abre rolada até a
    // próxima lição (#531) e o cabeçalho "ANDAR 1 · ELO 0–400" sai da tela; o roteiro tem de rolar para CIMA até ele antes de esperá-lo/afirmá-lo.
    @Test
    fun `lesson list that opens scrolled is scrolled up to its header before the header is awaited`() {
        scripts.forEach { f ->
            val lines = steps(f).map { it.trim() }
            lines.forEachIndexed { i, line ->
                val m = Regex("""openLink:\s*chesstier-debug://open/lessons/trail\?(\S*)""").find(line) ?: return@forEachIndexed
                val completed = Regex("""completed=(\d+)""").find(m.groupValues[1])?.groupValues?.get(1)?.toInt() ?: 0
                if (completed == 0) return@forEachIndexed
                // `scroll=top|bottom` (QA #782) abre a lista já numa ponta: nada a subir; o teste da paisagem-fonte13 cobre essa forma.
                if ("scroll=" in m.groupValues[1]) return@forEachIndexed
                val next = lines.drop(i + 1).takeWhile { !it.startsWith("- openLink:") && it != "- stopApp" }
                val header = next.indexOfFirst { "ANDAR 1 · ELO 0–400" in it && ("visible" in it || "text:" in it) }
                assertTrue(header >= 0, "${f.name}: lista com completed=$completed sem referência ao cabeçalho")
                // Sobe com scrollUntilVisible UP (timeout folgado, >= 120 s) ou com swipes determinísticos (repeat + swipe, ver paisagem-fonte13); nunca esperando o cabeçalho antes de subir.
                val up = next.indexOfFirst { it.startsWith("- scrollUntilVisible") || it.startsWith("- repeat:") }
                assertTrue(up in 0..header, "${f.name}: falta a subida (scrollUntilVisible ou repeat de swipes) antes do cabeçalho da lista que abre rolada")
                val block = next.drop(up).take(10).joinToString("\n")
                if (next[up].startsWith("- scrollUntilVisible")) {
                    assertTrue("direction: UP" in block && "ANDAR 1 · ELO 0–400" in block, "${f.name}: o scrollUntilVisible tem de ser direction: UP até o cabeçalho")
                    assertTrue((Regex("""timeout: (\d+)""").find(block)?.groupValues?.get(1)?.toInt() ?: 0) >= 120000, "${f.name}: timeout da subida < 120 s")
                } else {
                    assertTrue("- swipe:" in block, "${f.name}: o repeat tem de ser de swipes")
                }
                assertTrue(next.take(header).none { it.startsWith("- extendedWaitUntil") || it.startsWith("- assertVisible") } || up < header, "${f.name}: cabeçalho esperado antes de rolar")
            }
        }
    }

    // AC-LAY-01 (QA #782, paisagem-fonte13 1/3): rolar a lista de 15 lições em paisagem com fonte 1,3 sob carga era a origem da falha. O roteiro abre a lista
    // JÁ no topo (`scroll=top`) para o cabeçalho e JÁ no fim (`scroll=bottom`) para "Primeiros passos", sem swipe nem scrollUntilVisible nessa tela.
    @Test
    fun `ac-lay-01 landscape script opens the lessons list at an end instead of scrolling it`() {
        val lines = body("paisagem-fonte13").map { it.trim() }
        val list = lines.indices.filter { lines[it].startsWith("- openLink:") && "open/lessons/trail" in lines[it] }
        assertEquals(2, list.size, "uma abertura da lista para o cabeçalho e outra para o cartão")
        val top = list.first { "scroll=top" in lines[it] }
        val bottom = list.first { "scroll=bottom" in lines[it] }
        val header = lines.indexOfFirst { it == "visible: \"ANDAR 1 · ELO 0–400\"" }
        val card = lines.indexOfFirst { it == "visible: \"Primeiros passos\"" }
        assertTrue(header > top && card > bottom && header < bottom, "cada espera vem depois da abertura certa")
        val stop = lines.indices.first { it > bottom && lines[it] == "- stopApp" }
        val onList = lines.subList(top, stop)
        assertTrue(onList.none { it.startsWith("- swipe") || it.startsWith("- repeat:") || it.startsWith("- scrollUntilVisible") }, "sem rolagem na lista de lições: $onList")
    }

    // AC-VOZ-01..12, AC-REV-02, AC-JOG-01/07: cada roteiro `ac-*` cita o id no cabeçalho, nomeia os prints com o id e, se for de voz,
    // declara a checagem do log (`# voz:`) que o run-maestro.sh executa.
    @Test
    fun `ac scripts cite their id, name prints after the id and voice scripts declare the log check`() {
        scripts.filter { it.name.startsWith("ac-") }.forEach { f ->
            val id = f.nameWithoutExtension.replace(Regex("^(ac-[a-z]+-\\d+).*"), "$1").uppercase()
            assertTrue(f.readLines().first().startsWith("# $id"), "${f.name}: a primeira linha tem de citar $id")
            steps(f).mapNotNull { Regex("""takeScreenshot:\s*(\S+)""").find(it)?.groupValues?.get(1) }
                .forEach { assertTrue(it.startsWith(f.nameWithoutExtension + "-"), "${f.name}: print fora do padrão <id>-NN: $it") }
            val voice = f.readLines().any { Regex("""^#\s*voz:\s*\S""").containsMatchIn(it) }
            assertEquals(f.name.startsWith("ac-voz") || f.name.startsWith("ac-rev"), voice, "${f.name}: roteiro de voz sem '# voz:' (ou o contrário)")
        }
    }

    // AC-VOZ-13 (QA de 30/11, #754): os dois roteiros de lances injetados (`fala=sequencia|erro-grave`) provam a ordem sem corte e o corte do erro grave pelo log.
    @Test
    fun `ac-voz-13 injected scripts check the order and the alert cut in the voice log`() {
        val seq = File("../.maestro/ac-voz-13-sequencia.yaml").readText()
        assertTrue("fala=sequencia" in seq && "sem-cortada" in seq && "ordem-balao=OPINIAO.queen_early_poor,PARTIDA.mova" in seq)
        val alert = File("../.maestro/ac-voz-13-erro-grave.yaml").readText()
        assertTrue("fala=erro-grave" in alert && "cortada-por=erro-grave" in alert && "cortadas-so-por=erro-grave" in alert)
    }

    // AC-VOZ-13 (reprovação do QA #754): a fala de rotina é passageira e no emulador lento já tinha passado quando a espera começava (0/2 prints).
    // Nos roteiros injetados, só "JOGO LIVRE" (a tela) é espera obrigatória; as esperas de texto da fala são `optional` e quem prova é o log de voz.
    @Test
    fun `ac-voz-13 injected scripts do not fail on the transient bubble text`() {
        listOf("ac-voz-13-sequencia", "ac-voz-13-erro-grave").forEach { name ->
            val lines = File("../.maestro/$name.yaml").readLines()
            val waits = lines.indices.filter { lines[it].startsWith("- extendedWaitUntil") }
            assertTrue(waits.size >= 2, "$name: espera da tela e da fala")
            waits.forEach { i ->
                val block = lines.drop(i + 1).takeWhile { it.startsWith(" ") }
                val screen = block.any { "JOGO LIVRE" in it }
                assertEquals(!screen, block.any { it.trim() == "optional: true" }, "$name: só a espera da tela é obrigatória: $block")
            }
        }
    }

    private fun body(name: String) = steps(File("../.maestro/$name.yaml")).map { it.trim() }

    // AC-JOG-07 (reteste #685): desde o #677 o cabeçalho da partida livre é "JOGO LIVRE" (match_plate_free), não "ANDAR 1 · SARAH";
    // e o roteiro prova "Voltar pausa o relógio" comparando o relógio antes de Voltar e ao reabrir a aba (20 s fora não contam).
    @Test
    fun `ac-jog-07 asserts the free match header and that the clock is paused after Voltar`() {
        val lines = body("ac-jog-07")
        assertTrue(lines.none { it.contains("ANDAR") })
        assertTrue("- assertVisible: \"JOGO LIVRE\"" in lines)
        val back = lines.indexOf("- tapOn: \"Voltar\"")
        // Uma leitura do relógio antes de Voltar e outra ao reabrir a aba Jogo livre (onde ele aparece, já retomado).
        assertEquals(1, lines.take(back).count { it.startsWith("- copyTextFrom") }, "uma leitura do relógio antes de Voltar")
        val after = lines.drop(back + 1)
        val tab = after.indexOf("- tapOn: \"Jogo livre\"")
        assertTrue(tab >= 0, "depois de Voltar o roteiro abre a aba Jogo livre")
        assertEquals(1, after.count { it.startsWith("- copyTextFrom") }, "uma leitura do relógio depois de Voltar")
        assertTrue(after.indexOfFirst { it.startsWith("- copyTextFrom") } > tab, "o relógio só é lido depois de voltar à aba Jogo livre")
        assertTrue(after.any { it.startsWith("- assertTrue:") && "antes" in it && "depois" in it }, "compara as duas leituras")
    }

    // AC-JOG-07 (estabilidade sob carga): o limite fixo de 12 s quebrava quando o emulador sobrecarregado alongava os toques.
    // A asserção compara a diferença do relógio com o tempo de parede entre as duas leituras: parado fora da aba, ela fica ~20 s abaixo dele.
    @Test
    fun `ac-jog-07 compares the clock with the wall time between readings instead of a fixed limit`() {
        val lines = body("ac-jog-07")
        val check = lines.single { it.startsWith("- assertTrue:") }
        assertTrue("Date.now()" in lines.joinToString("\n"), "o roteiro mede o tempo de parede")
        assertTrue("output.t0" in check && "output.t1" in check, "a asserção usa o tempo de parede das duas leituras")
        assertTrue("< 12" !in check, "sem o limite fixo de 12 s")
    }

    // AC-JOG-07 (QA #782): a leitura 'antes' levou 17 s sob carga; t0 tem de ser gravado ANTES dela, senão o tempo de parede não cobre a leitura.
    @Test
    fun `ac-jog-07 records t0 before reading the clock before Voltar`() {
        val lines = body("ac-jog-07")
        val t0 = lines.indexOfFirst { it.startsWith("- evalScript:") && "output.t0" in it }
        val read = lines.indexOfFirst { it.startsWith("- copyTextFrom") }
        assertTrue(t0 in 0 until read, "t0 antes da primeira leitura do relógio")
    }

    // AC-VOZ-05 (QA #782): o toque caía depois do fim da fala. O atalho `fala=longa` põe uma fala longa conhecida e o roteiro toca logo depois do balão dela.
    @Test
    fun `ac-voz-05 taps right after the known long speech shows up, with no fixed pause`() {
        val text = File("../.maestro/ac-voz-05.yaml").readText()
        assertTrue("solve=1&fala=longa" in text)
        val lines = body("ac-voz-05")
        val long = lines.indexOfFirst { it.startsWith("visible: \"Dama cedo vira alvo") }
        val tap = lines.indexOf("- tapOn: \"Próxima posição\"")
        assertTrue(long in 0 until tap, "espera o balão da fala longa antes de tocar")
        assertTrue(lines.subList(long, tap).none { it.contains("§espera§") }, "sem pausa fixa entre o balão e o toque")
    }

    // AC-VOZ-05 (critério 1): sob carga, cortada→play incluía rede/disco/emulador e reprovava sem regressão. O gate mede toque→corte (o que o
    // app controla), exige que o toque pegue uma fala em curso e deixa pedido→fala→play como informativo (voice_check.py: VOZ INFO).
    @Test
    fun `ac-voz-05 gates tap to cut on a speech in progress and not cut to play`() {
        val voz = File("../.maestro/ac-voz-05.yaml").readLines().first { it.startsWith("# voz:") }
        assertTrue("toque-corte-ms=300" in voz && "toque-em-fala" in voz && "min-cortada=1" in voz, voz)
        assertTrue("cortada-play-ms" !in voz, "cortada→play mistura rede/disco com o que o app controla")
        val lines = body("ac-voz-05")
        val wait = lines.indexOfFirst { it == "visible: \"Próxima posição\"" }
        assertTrue(Regex("""timeout: (\d+)""").find(lines[wait + 1])!!.groupValues[1].toInt() >= 120000, "folga na espera por 'Próxima posição'")
        assertTrue(wait in 0 until lines.indexOf("- tapOn: \"Próxima posição\""))
    }

    // AC-REV-02 (reteste #685): a saudação do mapa cortada não reprova; só o corte de REV.* (a regra geral `sem-cortada` fica para os outros).
    @Test
    fun `ac-rev-02 checks cuts only for the review lines`() {
        val voz = File("../.maestro/ac-rev-02.yaml").readLines().first { it.startsWith("# voz:") }
        assertTrue("sem-cortada=REV" in voz && "sem-cortada " !in voz)
        listOf("ac-voz-05-sem-corte").forEach { assertTrue(File("../.maestro/$it.yaml").readText().contains("sem-cortada")) }
    }

    // AC-VOZ-12 (QA #685): "Voz ligada: desligar" fica na aba Coach do menu da partida.
    @Test
    fun `ac-voz-12 opens the Coach tab before the voice button`() {
        val lines = body("ac-voz-12")
        val menu = lines.indexOf("- tapOn: \"Opções da partida\"")
        val button = lines.indexOfFirst { it.startsWith("visible: \"Voz ligada: desligar\"") }
        assertTrue(menu >= 0 && button > menu)
        assertTrue("- tapOn: \"Coach\"" in lines.subList(menu, button), "falta abrir a aba Coach antes do botão de voz")
    }

    // AC-VOZ-01/03/11 (QA #685): o openLink seguinte à partida livre reabria a livre salva; entre as telas, clearState e nunca stopApp.
    @Test
    fun `ac-voz-01, 03 and 11 clear the state before every later openLink`() {
        listOf("ac-voz-01", "ac-voz-03", "ac-voz-11").forEach { n ->
            val lines = body(n)
            assertTrue("- stopApp" !in lines, "$n: stopApp guarda a partida livre")
            lines.indices.filter { lines[it].startsWith("- openLink:") }.forEach { i ->
                assertEquals("- clearState", lines.getOrNull(i - 1), "$n: openLink da linha ${i + 1} sem clearState antes")
            }
        }
    }

    // AC-VOZ-08 (QA #685): o balão MAPA.volta.2 cobre "Para levar daqui"; o roteiro afirma o lance-chave da revisão.
    @Test
    fun `ac-voz-08 does not assert the fragile Para levar daqui`() {
        val lines = body("ac-voz-08")
        assertTrue(lines.none { "Para levar daqui" in it })
        assertTrue("- assertVisible: \"Lance-chave 1 de 1.*\"" in lines)
    }

    // A Sarah em cena na partida livre (achado QA #685): o Elo 800 é do oponente (oelo) e o andar vem de floor=1.
    // Desde o #780/#792 a Sarah só está na partida livre se for escolhida (`tutor=sarah` no atalho) ou forçada (`fala=`, debug).
    @Test
    fun `free match links put sarah on scene with floor and take the opponent elo from oelo`() {
        scripts.filter { it.name.startsWith("ac-") }.forEach { f ->
            steps(f).filter { "open/free-match" in it }.forEach {
                assertTrue("floor=1" in it && "oelo=800" in it && "&elo=" !in it, "${f.name}: free-match sem floor=1&oelo=800: $it")
            }
        }
    }

    private fun freeMatchParams(line: String) = line.substringAfter("open/free-match?").split('&')
        .associate { kv -> kv.substringBefore('=') to URLDecoder.decode(kv.substringAfter('=', ""), "UTF-8") }

    // AC-JOG-12/13 (#780/#792), gate v7: o Jogo livre não tem tutor. Os roteiros de VOZ DA SARAH na partida livre só provam alguma coisa se a Sarah
    // estiver na partida: ou o atalho a escolhe (`tutor=sarah`, `fala=` força o tutor no debug), ou o roteiro a escolhe na sheet "Contra quem você joga?".
    @Test
    fun `ac-jog-13 voice scripts that play the free match have the sarah chosen as the opponent`() {
        val voice = listOf("ac-voz-01", "ac-voz-03", "ac-voz-04", "ac-voz-06", "ac-voz-07", "ac-voz-07-aberturas", "ac-voz-11", "ac-voz-12", "ac-voz-13-sequencia", "ac-voz-13-erro-grave")
        voice.forEach { n ->
            val lines = body(n)
            lines.filter { it.startsWith("- openLink:") && "open/free-match" in it }.forEach {
                val p = freeMatchParams(it)
                assertTrue(p["tutor"] == "sarah" || p["fala"] != null, "$n: free-match sem a Sarah (tutor=sarah ou fala=): $it")
                assertNotNull(debugFreeMatch(p.filterKeys { k -> k !in seedKeys }), "$n: atalho free-match recusado: $it")
            }
            // Pela sheet: cada "Começar a partida" é seguido da sheet, da escolha da Sarah e de "Jogar", nessa ordem.
            lines.indices.filter { lines[it] == "- tapOn: \"Começar a partida\"" }.forEach { i ->
                val rest = lines.drop(i + 1)
                val sheet = rest.indexOf("visible: \"Contra quem você joga?\"")
                val sarah = rest.indexOf("- tapOn: \"Sarah.*\"")
                val play = rest.indexOf("- tapOn: \"Jogar\"")
                assertTrue(sheet in 0 until sarah && sarah in 0 until play, "$n: depois de 'Começar a partida' falta a sheet, a escolha 'Sarah' e 'Jogar' nessa ordem")
            }
            val viaSheet = lines.any { it == "- tapOn: \"Começar a partida\"" }
            val viaLink = lines.any { it.startsWith("- openLink:") && "open/free-match" in it }
            assertTrue(viaSheet || viaLink, "$n: não começa nenhuma partida livre")
            // A Sarah só aparece na sheet se estiver apresentada (AC-VOZ-16): o link do preparo traz parâmetros, que pulam as boas-vindas e a marcam.
            if (viaSheet) assertTrue(lines.any { it.startsWith("- openLink:") && "open/free-play/setup?" in it && "coach=sarah" in it && "presented=sarah" in it }, "$n: abre o preparo sem a Sarah apresentada (gate v8: firstSteps não apresenta; use presented=sarah)")
        }
    }

    // AC-JOG-13 (#792), gate v7: "Começar a partida" abre a sheet; sem tocar "Jogar" a partida não começa. Vale para todo roteiro e para o walk.
    @Test
    fun `every script that taps Começar a partida taps Jogar on the opponent sheet before waiting for the match`() {
        scripts.forEach { f ->
            val lines = steps(f).map { it.trim() }
            lines.indices.filter { lines[it] == "- tapOn: \"Começar a partida\"" }.forEach { i ->
                val rest = lines.drop(i + 1)
                val play = rest.indexOf("- tapOn: \"Jogar\"")
                val match = rest.indexOfFirst { it.contains("Sem lances ainda") || it == "visible: \"JOGO LIVRE\"" }
                assertTrue(play >= 0 && (match < 0 || play < match), "${f.name}: depois de 'Começar a partida' falta tocar 'Jogar' na sheet antes de esperar a partida")
            }
        }
        val walk = File("../scripts/qa/walk.sh").readText()
        val flow = walk.substringAfter("flow_free_match()").substringBefore("board_move")
        assertTrue(flow.indexOf("Contra quem você joga?") in 0 until flow.indexOf("tap_exact \"Jogar\""), "walk.sh: flow_free_match não passa pela sheet")
        assertTrue(flow.indexOf("tap_exact \"Jogar\"") in 0 until flow.indexOf("Sem lances ainda"), "walk.sh: 'Jogar' vem antes de esperar a partida")
    }

    // AC-VOZ-07 (lote 5, #759/#766), gate v7: um roteiro de aberturas prova no log a Vienense, o Londres e o Caro-Kann nomeados pela Sarah.
    @Test
    fun `ac-voz-07 openings script plays the three lines against the chosen sarah and checks the spoken names in the log`() {
        val text = File("../.maestro/ac-voz-07-aberturas.yaml").readText()
        val lines = body("ac-voz-07-aberturas")
        val moves = lines.filter { it.startsWith("- openLink:") }.map { freeMatchParams(it)["moves"] }
        assertEquals(listOf("e4,e5,Nc3", "d4,d5,Bf4", "e4,c6,d4"), moves)
        lines.filter { it.startsWith("- openLink:") }.forEach { assertEquals("sarah", freeMatchParams(it)["tutor"], it) }
        // O anúncio é evento do jogador: nenhuma lista termina no lance do oponente (o Caro-Kann `e4,c6` ficaria mudo).
        assertTrue(moves.all { it!!.split(',').size % 2 == 1 }, "a lista tem de terminar num lance do jogador: $moves")
        assertTrue("fala-id=NOME.27,NOME.37,NOME.09" in text, "o log tem de provar Vienense (NOME.27), Londres (NOME.37) e Caro-Kann (NOME.09), nessa ordem")
        assertTrue("sem-tts-sarah" in text && "sem-miss" in text)
        assertEquals(3, lines.count { it == "- clearState" }, "um clearState antes de cada partida")
    }

    // AC-VOZ-01/03/04/06/07/11/12, gate v9 (#797/#792): contra a Sarah escolhida na sheet o balão de abertura do Jogo livre é "Jogo livre contra Sarah · Elo N fixo…"
    // (MatchNotice.Free, até o 1º lance). A saudação antiga ("Peças no lugar…") não aparece mais ali; esperá-la reprovava os 7 roteiros por 30 s.
    @Test
    fun `ac-voz scripts that open the free match wait for the Sarah opening bubble and not the old greeting`() {
        val old = listOf("Peças no lugar", "Respira fundo", "Sem pressa", "Hoje vale", "Estou aqui", "Vamos treinar", "Mais uma partida", "Confio no seu jogo")
        listOf("01", "03", "04", "06", "07", "11", "12").forEach { n ->
            val text = File("../.maestro/ac-voz-$n.yaml").readText()
            val lines = body("ac-voz-$n")
            assertTrue(old.none { it in text.lines().filter { l -> !l.trimStart().startsWith("#") }.joinToString("\n") }, "ac-voz-$n: ainda espera a saudação antiga")
            val starts = lines.count { it == "- tapOn: \"Jogar\"" }
            val waits = lines.count { it == "visible: \"Jogo livre contra Sarah.*\"" }
            assertTrue(starts >= 1 && waits == starts, "ac-voz-$n: cada partida livre começada pela sheet espera o balão 'Jogo livre contra Sarah' ($starts partidas, $waits esperas)")
        }
    }
}

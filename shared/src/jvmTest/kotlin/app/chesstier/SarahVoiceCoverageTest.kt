package app.chesstier

import app.chesstier.analysis.OpeningIdeas
import app.chesstier.coach.reaction.Expression
import app.chesstier.coach.writer.EventCatalog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Cobertura total da voz da Sarah (#651): toda fala dela, no mapa, na partida e no Jogo livre, vem do catálogo com id.
 * Falha se uma fala nova entrar no código ou nas strings sem id, ou se o catálogo perder uma fala que o código pede.
 */
class SarahVoiceCoverageTest {
    private val bankFile = File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json")
    private val stringsFile = File("../composeApp/src/commonMain/composeResources/values/strings.xml")
    private val facadeFile = File("src/commonMain/kotlin/app/chesstier/TrainingFacade.kt")
    private val root get() = Json.parseToJsonElement(bankFile.readText()).jsonObject

    private fun section(name: String): List<JsonObject> = (root[name] as? JsonArray).orEmpty().map { it.jsonObject }
    private fun text(o: JsonObject) = o.getValue("texto").jsonPrimitive.content
    private fun id(o: JsonObject) = o.getValue("id").jsonPrimitive.content

    /** Toda fala do catálogo (eventos, bordões, lições, falas fixas): id → texto. */
    private fun allLines(): Map<String, String> = listOf("eventos", "bordoes", "licoes", "falas").flatMap { section(it) }.associate { id(it) to text(it) }

    @Test fun everyFixedLineHasIdTagExpressionAndPlainText() {
        val problems = section("falas").flatMap { o ->
            val id = id(o); val t = text(o)
            buildList {
                if (!ID.matches(id)) add("$id: id fora do padrão")
                if (o["tag"]?.jsonPrimitive?.content !in TAGS) add("$id: tag ${o["tag"]}")
                (o["expressao"]?.jsonPrimitive?.content)?.let { if (Expression.byId(it) == null) add("$id: expressão $it") }
                if (o["expressao"] == null) add("$id: sem expressão")
                if (t.any { it.isDigit() } || "{" in t) add("$id: algarismo ou espaço para preencher")
                if (Regex("""(?U)\b[a-h][1-8]\b""").containsMatchIn(t)) add("$id: casa no áudio")
                if (t.length !in 8..160) add("$id: tamanho ${t.length}")
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
        val ids = section("falas").map(::id)
        assertEquals(ids.size, ids.toSet().size, "ids repetidos")
        assertEquals(allLines().size, section("eventos").size + section("bordoes").size + section("licoes").size + ids.size, "id repetido entre seções")
    }

    @Test fun everyKeyTheFacadeAsksForExistsInTheCatalog() {
        val catalog = EventCatalog.parse(bankFile.readText())
        val asked = SAY_FIXED.findAll(facadeFile.readText()).map { it.groupValues[1] to it.groupValues[2] }.toSet()
        assertTrue(asked.size >= 12, "esperava achar os sayFixed da fachada, achei ${asked.size}")
        val missing = asked.filter { (f, k) -> catalog.variants(f, k).isEmpty() }
        assertTrue(missing.isEmpty(), "chaves pedidas pela fachada que o catálogo não tem: $missing")
        assertNotNull(catalog.fixed("PARTIDA", "inicio") { 0 })
    }

    /** Toda fala da fachada passa por [sayFixed], leva ids do catálogo ou está na lista curta de exceções (texto de outro coach). */
    @Test fun noSpokenLineInTheFacadeLacksAnId() {
        val offenders = facadeFile.readLines().withIndex().filter { (_, l) ->
            val t = l.trim()
            SAY_CALL.containsMatchIn(t) && !t.startsWith("private fun say(") && !t.startsWith("///") && !t.startsWith("*") &&
                ALLOWED_SAY.none { it in t }
        }.map { (i, l) -> "TrainingFacade.kt:${i + 1}: ${l.trim()}" }
        assertTrue(offenders.isEmpty(), "falas sem id do catálogo (use sayFixed ou passe ids):\n" + offenders.joinToString("\n"))
    }

    @Test fun everySpokenStringIsTheCatalogTextOfAnId() {
        val xml = stringsFile.readText()
        val strings = Regex("""<string name="([^"]+)">(.*?)</string>""").findAll(xml).associate { it.groupValues[1] to it.groupValues[2].replace("\\'", "'") }
        val lines = allLines()
        val spoken = strings.keys.filter { SPOKEN_NAME.containsMatchIn(it) }.toSet()
        val registered = SPOKEN_STRINGS.keys
        assertEquals(emptySet(), spoken - registered, "string falada pela Sarah sem id no catálogo: registre em SPOKEN_STRINGS e no catálogo")
        val wrong = SPOKEN_STRINGS.filter { (name, id) -> lines[id] == null || strings[name] != lines[id] }.keys
        assertTrue(wrong.isEmpty(), "string diferente do texto do catálogo (a voz acha o MP3 pelo texto): $wrong")
    }

    /**
     * #631 / AC-TUT-01: a frase do momento de ensino vem do catálogo (o regex acima não vê `moment.key`, que é variável).
     * Toda chave que `TeachingMoments.build` pode devolver tem fala `ENSINO.<chave>.N` com tag e expressão válidas.
     */
    @Test fun everyTeachingMomentKeyIsInTheCatalogWithTagAndExpression() {
        val catalog = EventCatalog.parse(bankFile.readText())
        val falas = section("falas").associateBy(::id)
        val problems = buildList {
            for (key in app.chesstier.coach.director.TeachingMoments.KEYS) {
                val clips = catalog.variants("ENSINO", key)
                if (clips.isEmpty()) add("ENSINO.$key: sem fala no catálogo")
                for (c in clips) {
                    val o = falas[c.id]
                    if (o == null) { add("${c.id}: fora da seção falas"); continue }
                    if (o["tag"]?.jsonPrimitive?.content !in TAGS) add("${c.id}: tag ${o["tag"]}")
                    if (o["expressao"]?.jsonPrimitive?.content?.let(Expression::byId) == null) add("${c.id}: expressão ${o["expressao"]}")
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
        val extra = catalog.family("ENSINO").map { it.id.split('.')[1] }.toSet() - app.chesstier.coach.director.TeachingMoments.KEYS
        assertTrue(extra.isEmpty(), "fala ENSINO sem chave em TeachingMoments.KEYS: $extra")
    }

    @Test fun theOldPhraseBankIsCoveredByCatalogFamilies() {
        val catalog = EventCatalog.parse(bankFile.readText())
        val frases = root.getValue("frases").jsonObject
        val gaps = buildList {
            for (key in frases.getValue("OPINION").jsonObject.keys) if (catalog.variants("OPINIAO", key).isEmpty()) add("OPINIAO.$key")
            for (key in frases.getValue("CORRECT_FIRST").jsonObject.keys) if (catalog.variants("CORRIGE", key).isEmpty()) add("CORRIGE.$key")
            for (key in frases.getValue("CORRECT_AGAIN").jsonObject.keys) if (catalog.variants("LEMBRA", key).isEmpty()) add("LEMBRA.$key")
            if (catalog.variants("CORRIGE", "ok").isEmpty()) add("CORRIGE.ok")
            if (catalog.variants("SOLTA", "perdida").isEmpty()) add("SOLTA.perdida")
        }
        assertTrue(gaps.isEmpty(), "falas do banco antigo sem id no catálogo: $gaps")
    }

    /** Cada família do `ideas.json` tem a sua fala falada (`IDEIA.<chave>.1`); a ideia concreta, com casas, só vai no detalhe (#651, lote 4). */
    @Test fun everyOpeningFamilyHasASpokenIdeaLine() {
        val catalog = EventCatalog.parse(bankFile.readText())
        val ideas = OpeningIdeas.parse(File("../composeApp/src/commonMain/composeResources/files/openings/ideas.json").readText())
        assertTrue(ideas.ideas.size >= 36 && ideas.rejected == 0, "esperava as 36 famílias, achei ${ideas.ideas.size}")
        val missing = ideas.ideas.filter { catalog["IDEIA.${it.voiceKey}.1"] == null }.map { it.family }
        assertTrue(missing.isEmpty(), "família sem fala falada no catálogo: $missing")
        val extra = catalog.family("IDEIA").map { it.id } - ideas.ideas.map { "IDEIA.${it.voiceKey}.1" }.toSet()
        assertTrue(extra.isEmpty(), "fala de ideia sem família no ideas.json: $extra")
    }

    /** As falas de lição que antes eram texto de tela (adversário, vez, objetivo, dica) existem no catálogo e a tela pede pelo id. */
    @Test fun lessonPuzzleLinesAreCatalogLines() {
        val ids = listOf("adversario", "sua_vez", "objetivo_mate", "objetivo_material", "objetivo_promover", "objetivo_melhor", "dica_peca", "dica_lance", "dica_tema")
        val lines = allLines()
        assertEquals(emptyList(), ids.filter { "PUZZLE.$it.1" !in lines })
    }

    @Test fun fixedLinesVaryAndAvoidTheLastOne() {
        val catalog = EventCatalog.parse(bankFile.readText())
        val all = catalog.variants("PARTIDA", "inicio")
        assertTrue(all.size >= 6, "a abertura da partida precisa de variações")
        val random = Random(7)
        repeat(50) {
            val last = all.random(random).text
            assertNotEquals(last, catalog.fixed("PARTIDA", "inicio", last) { random.nextInt(it) }!!.text)
        }
        assertEquals(null, catalog.fixed("NAO", "existe") { 0 })
    }

    private companion object {
        val ID = Regex("""[A-Z_]+(\.[a-z0-9_]+)+\.\d+""")
        val TAGS = setOf("warm", "concerned", "excited", "happy", "thoughtful", "playful", "calm")
        val SAY_FIXED = Regex("""sayFixed\(\s*"([A-Z_]+)",\s*"([a-z0-9_]+)"""")
        val SAY_CALL = Regex("""(?<![A-Za-z.])say\(""")
        // say( que o teste aceita (inclui as falas do gancho de QA SEQUENCE/SEVERE_MISTAKE, #753/AC-VOZ-13: o clipe vem de clipById e leva o id do catálogo): a abertura da lição (texto do catálogo de lições, achado pelo texto), a definição, o eco de sayFixed (já com o id) e as falas de texto de outro coach/lição.
        val ALLOWED_SAY = listOf("line?.ids.orEmpty())", "line?.ids.orEmpty(), follow = follow, keep = keepsTurn(spec), alert = isSevereMistake(spec)) {", "say(clip.text", "say(routine.text, true, listOf(routine.id))", "say(severe.text, true, listOf(severe.id), keep = true, alert = true)", "say(fallback", "say(review, ids = reviewIds)", "say(message.text)", "say(text, aloud = false)", "say(it, aloud = false)", "say(text, owner = SARAH_ID)")
        val SPOKEN_NAME = Regex("""(_speech|^fs_setup_hint_|^fs_speech_|^intro_greeting_sarah$|^fs_capture_(wrong|right)$|^lesson_puzzle_(opponent_move|prompt|goal_(mate|win_material|promote|best_move)|hint_(piece|path|theme))$)""")
        /** Strings que a Sarah fala (nome do recurso → id da fala no catálogo); o texto das duas tem de ser igual. */
        val SPOKEN_STRINGS: Map<String, String> = mapOf(
            "intro_greeting_sarah" to "MAPA.intro.1",
            "fs_board_speech" to "PASSOS.tabuleiro.1",
            "fs_values_speech" to "PASSOS.valores.1",
            "fs_done_speech" to "PASSOS.fim.1",
            "fs_test_wrong_speech" to "PASSOS.teste_errou.1",
            "fs_capture_speech_0" to "PASSOS.captura_pense.1",
            "fs_capture_speech_1" to "PASSOS.captura_pense.1",
            "fs_capture_speech_2" to "PASSOS.captura_luz.1",
            "fs_capture_wrong" to "PASSOS.captura_quase.1",
            "fs_capture_right" to "PASSOS.captura_certa.1",
            "lesson_puzzle_opponent_move" to "PUZZLE.adversario.1",
            "lesson_puzzle_prompt" to "PUZZLE.sua_vez.1",
            "lesson_puzzle_goal_mate" to "PUZZLE.objetivo_mate.1",
            "lesson_puzzle_goal_win_material" to "PUZZLE.objetivo_material.1",
            "lesson_puzzle_goal_promote" to "PUZZLE.objetivo_promover.1",
            "lesson_puzzle_goal_best_move" to "PUZZLE.objetivo_melhor.1",
            "lesson_puzzle_hint_piece" to "PUZZLE.dica_peca.1",
            "lesson_puzzle_hint_path" to "PUZZLE.dica_lance.1",
            "lesson_puzzle_hint_theme" to "PUZZLE.dica_tema.1",
            "fs_setup_speech_0" to "PASSOS.arrume_0.1",
            "fs_setup_speech_1" to "PASSOS.arrume_1.1",
            "fs_setup_speech_2" to "PASSOS.arrume_2.1",
            "fs_setup_speech_3" to "PASSOS.arrume_3.1",
            "fs_setup_speech_4" to "PASSOS.arrume_4.1",
            "fs_setup_speech_5" to "PASSOS.arrume_5.1",
            "fs_setup_hint_pawn" to "PASSOS.dica_peao.1",
            "fs_setup_hint_rook" to "PASSOS.dica_torre.1",
            "fs_setup_hint_knight" to "PASSOS.dica_cavalo.1",
            "fs_setup_hint_bishop" to "PASSOS.dica_bispo.1",
            "fs_setup_hint_queen" to "PASSOS.dica_dama.1",
            "fs_setup_hint_king" to "PASSOS.dica_rei.1",
            "fs_setup_hint_side" to "PASSOS.dica_lado.1",
            "fs_speech_rook" to "PASSOS.anda_torre.1",
            "fs_speech_bishop" to "PASSOS.anda_bispo.1",
            "fs_speech_queen" to "PASSOS.anda_dama.1",
            "fs_speech_knight" to "PASSOS.anda_cavalo.1",
            "fs_speech_king" to "PASSOS.anda_rei.1",
            "fs_speech_pawn" to "PASSOS.anda_peao.1",
            "fs_challenge_speech_open_rook" to "PASSOS.desafio_abre_torre.1",
            "fs_challenge_speech_hint_rook" to "PASSOS.desafio_dica_torre.1",
            "fs_challenge_speech_done_rook_1" to "PASSOS.desafio_fim_torre.1",
            "fs_challenge_speech_done_rook_2" to "PASSOS.desafio_fim_torre.2",
            "fs_challenge_speech_miss_rook_1" to "PASSOS.desafio_erro_torre.1",
            "fs_challenge_speech_miss_rook_2" to "PASSOS.desafio_erro_torre.2",
            "fs_challenge_speech_open_bishop" to "PASSOS.desafio_abre_bispo.1",
            "fs_challenge_speech_hint_bishop" to "PASSOS.desafio_dica_bispo.1",
            "fs_challenge_speech_done_bishop_1" to "PASSOS.desafio_fim_bispo.1",
            "fs_challenge_speech_done_bishop_2" to "PASSOS.desafio_fim_bispo.2",
            "fs_challenge_speech_miss_bishop_1" to "PASSOS.desafio_erro_bispo.1",
            "fs_challenge_speech_miss_bishop_2" to "PASSOS.desafio_erro_bispo.2",
            "fs_challenge_speech_open_queen" to "PASSOS.desafio_abre_dama.1",
            "fs_challenge_speech_hint_queen" to "PASSOS.desafio_dica_dama.1",
            "fs_challenge_speech_done_queen_1" to "PASSOS.desafio_fim_dama.1",
            "fs_challenge_speech_done_queen_2" to "PASSOS.desafio_fim_dama.2",
            "fs_challenge_speech_miss_queen_1" to "PASSOS.desafio_erro_dama.1",
            "fs_challenge_speech_miss_queen_2" to "PASSOS.desafio_erro_dama.2",
            "fs_challenge_speech_open_knight" to "PASSOS.desafio_abre_cavalo.1",
            "fs_challenge_speech_hint_knight" to "PASSOS.desafio_dica_cavalo.1",
            "fs_challenge_speech_done_knight_1" to "PASSOS.desafio_fim_cavalo.1",
            "fs_challenge_speech_done_knight_2" to "PASSOS.desafio_fim_cavalo.2",
            "fs_challenge_speech_miss_knight_1" to "PASSOS.desafio_erro_cavalo.1",
            "fs_challenge_speech_miss_knight_2" to "PASSOS.desafio_erro_cavalo.2",
            "fs_challenge_speech_open_king" to "PASSOS.desafio_abre_rei.1",
            "fs_challenge_speech_hint_king" to "PASSOS.desafio_dica_rei.1",
            "fs_challenge_speech_done_king_1" to "PASSOS.desafio_fim_rei.1",
            "fs_challenge_speech_done_king_2" to "PASSOS.desafio_fim_rei.2",
            "fs_challenge_speech_miss_king_1" to "PASSOS.desafio_erro_rei.1",
            "fs_challenge_speech_miss_king_2" to "PASSOS.desafio_erro_rei.2",
            "fs_challenge_speech_open_pawn" to "PASSOS.desafio_abre_peao.1",
            "fs_challenge_speech_hint_pawn" to "PASSOS.desafio_dica_peao.1",
            "fs_challenge_speech_done_pawn_1" to "PASSOS.desafio_fim_peao.1",
            "fs_challenge_speech_done_pawn_2" to "PASSOS.desafio_fim_peao.2",
            "fs_challenge_speech_miss_pawn_1" to "PASSOS.desafio_erro_peao.1",
            "fs_challenge_speech_miss_pawn_2" to "PASSOS.desafio_erro_peao.2",
        )
    }
}

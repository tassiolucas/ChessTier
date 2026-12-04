package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame
import app.chesstier.chess.NotationKind
import app.chesstier.chess.NotationParser
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * AC-ACA-19 (docs/aceite/academia.md): os planos de Brancas e Pretas de cada ficha explicam o PORQUÊ, em linguagem de
 * iniciante, e nenhum plano é só uma lista de lances. O critério do Dono vira regras objetivas ([PlanRules]):
 *  1. cada plano tem um verbo de objetivo (para, porque, mirando, ameaçando…);
 *  2. toda frase que cita lance ou casa traz o objetivo na mesma frase;
 *  3. o texto fora da notação pesa mais que a notação (não é lista de lances);
 *  4. Pretas: "Quando as Brancas fazem A, responda B porque C";
 *  5. cada lado diz o que acontece se o adversário ignorar a ideia;
 *  6. termo técnico vem explicado entre parênteses;
 *  7. os lances citados são legais e do lado certo, jogados na posição da linha da ficha;
 *  8. o tamanho na tela fica parecido com o de antes (planos curtos).
 *
 * Continuação (#809, mesmo id AC-ACA-19): ESTRUTURA e ARMADILHAS seguem o mesmo critério ([PlanRules.structure],
 * [PlanRules.trap], [PlanRules.noTrap]): frases curtas; a estrutura diz que peões nascem e o que ela pede; a armadilha diz
 * porque funciona e o que acontece com quem cai; a ficha sem armadilha diz porque e o que vigiar; termo técnico (diagonal
 * grande, ala da dama, fianqueto, coluna aberta…) vem explicado entre parênteses.
 */
class FichaPlansDidacticTest {
    private val root = File("../composeApp/src/commonMain/composeResources")
    private val book by lazy { assertNotNull(FichaBookReader.parse(File(root, "files/academy/openings/fichas.json").readText())) }

    // ----- as regras funcionam em texto de exemplo (prova de que pegam o defeito, sem depender do JSON) -----
    private val london = ficha("london", "d4 d5 Nf3 Nf6 Bf4")

    @Test fun `AC-ACA-19 a lista de lances do print do Dono e reprovada`() {
        val v = PlanRules.white(london, "Desenvolver Bf4, e3, c3, Cf3, Cbd2 e Bd3, depois jogar Ce5.")
        assertTrue(v.any { it.contains("sem objetivo") }, "$v")
        assertTrue(v.any { it.contains("lista de lances") }, "$v")
        val b = PlanRules.black(london, "Responder com ...c5 e ...Cc6 e atacar d4.")
        assertTrue(b.any { it.contains("Quando") }, "$b")
    }

    @Test fun `AC-ACA-19 um plano com porque passa nas regras`() {
        val w = "Jogue Bf4 para o bispo vigiar a casa b8 e e5, antes de e3 fechar a saída dele. Sem isso, ele fica preso atrás dos peões."
        assertEquals(emptyList(), PlanRules.white(london, w))
        val b = "Quando as Brancas jogam Bf4, responda ...c5 para atacar o peão d4, porque sem ele a ideia das Brancas perde força."
        assertEquals(emptyList(), PlanRules.black(london, b))
    }

    @Test fun `AC-ACA-19 lance do lado errado ou ilegal e reprovado`() {
        val ilegal = PlanRules.white(london, "Jogue Dh5 para atacar o rei, porque a dama pressiona o peão h7.")
        assertTrue(ilegal.any { it.contains("ilegal") }, "$ilegal")
        val lado = PlanRules.white(london, "Jogue Bf4 para ganhar espaço e depois ...Cc6 para atacar o centro.")
        assertTrue(lado.any { it.contains("lado") }, "$lado")
    }

    @Test fun `AC-ACA-19 termo tecnico sem explicacao e reprovado`() {
        val sem = PlanRules.white(london, "Jogue g3 e faça o fianqueto para o bispo ganhar a diagonal longa.")
        assertTrue(sem.any { it.contains("fianqueto") }, "$sem")
        val com = PlanRules.white(london, "Jogue g3 e faça o fianqueto (bispo na casa g2, atrás do peão g3) para ele mirar a diagonal longa.")
        assertTrue(com.none { it.contains("fianqueto") }, "$com")
    }

    // ----- o conteúdo real -----
    @Test fun `AC-ACA-19 os 47 planos reais explicam o porque`() {
        assertTrue(book.fichas.size >= 45, "só ${book.fichas.size} fichas")
        val problems = book.fichas.flatMap { f ->
            PlanRules.side(f, f.whitePlans, white = true).map { "${f.id} Brancas: $it" } +
                PlanRules.side(f, f.blackPlans, white = false).map { "${f.id} Pretas: $it" }
        }
        assertEquals(emptyList(), problems, "${problems.size} problema(s) nos planos:\n" + problems.take(400).joinToString("\n"))
    }


    // ----- #809: estrutura e armadilhas (regras de exemplo) -----
    @Test fun `AC-ACA-19 estrutura generica do print do Dono e reprovada`() {
        val v = PlanRules.structure("Defesa de manobra; os erros típicos são estruturais.")
        assertTrue(v.any { it.contains("pede") }, "$v")
        assertTrue(v.any { it.contains("peões") }, "$v")
        val j = PlanRules.structure("As Pretas têm uma maioria na ala da dama e a coluna c semiaberta. Isso pede que você avance os peões para abrir linhas, porque assim as torres entram.")
        assertTrue(j.any { it.contains("ala da dama") }, "$j")
        assertTrue(j.any { it.contains("coluna c semiaberta") }, "$j")
    }

    @Test fun `AC-ACA-19 estrutura que explica o que nasce e o que pede passa`() {
        val ok = "Os peões brancos em d4 e e3 formam uma cadeia (fila de peões em diagonal, um protegendo o outro). Isso pede que o bispo jogue fora dela, porque senão ele fica preso atrás dos próprios peões."
        assertEquals(emptyList(), PlanRules.structure(ok))
    }

    @Test fun `AC-ACA-19 armadilha sem dizer o que acontece com quem cai e reprovada`() {
        val v = PlanRules.trap("Um sacrifício de cavalo cheio de ameaças; o resultado é caótico e muito tático.")
        assertTrue(v.any { it.contains("quem cai") }, "$v")
        assertTrue(v.any { it.contains("porque") }, "$v")
    }

    @Test fun `AC-ACA-19 armadilha que explica porque e consequencia passa`() {
        val ok = "As Pretas caem se pegam o peão de e4, porque a dama branca cria uma cravada (peça presa contra o rei) na coluna e. Quem cai perde um cavalo sem receber nada em troca."
        assertEquals(emptyList(), PlanRules.trap(ok))
    }

    @Test fun `AC-ACA-19 ficha sem armadilha precisa dizer porque e o que vigiar`() {
        val v = PlanRules.noTrap("Defesa de manobra, sem armadilha famosa.")
        assertTrue(v.any { it.contains("porque") }, "$v")
        assertTrue(v.any { it.contains("vigiar") }, "$v")
        val ok = "Não há armadilha curta porque o jogo é lento e de plano. Vigie o centro: se você demorar, as Brancas ocupam o espaço."
        assertEquals(emptyList(), PlanRules.noTrap(ok))
    }

    @Test fun `AC-ACA-19 termos novos diagonal grande coluna aberta e fianqueto exigem explicacao`() {
        val v = PlanRules.structure("Os bispos ficam na diagonal grande depois do fianqueto. Isso pede uma coluna aberta, porque as torres precisam dela.")
        listOf("diagonal grande", "fianqueto", "coluna aberta").forEach { t -> assertTrue(v.any { it.contains(t) }, "$t em $v") }
    }

    // ----- #809: o conteúdo real -----
    @Test fun `AC-ACA-19 as 47 estruturas explicam que peoes nascem e o que pedem`() {
        val problems = book.fichas.flatMap { f -> PlanRules.structure(f.structure).map { "${f.id}: $it" } }
        assertEquals(emptyList(), problems, "${problems.size} problema(s) nas estruturas:\n" + problems.take(400).joinToString("\n"))
    }

    @Test fun `AC-ACA-19 as armadilhas das 47 fichas explicam o porque e o que acontece com quem cai`() {
        val problems = book.fichas.flatMap { f ->
            f.traps.flatMap { t -> PlanRules.trap(t.idea).map { "${f.id} «${t.name}»: $it" } } +
                (if (f.traps.isEmpty()) PlanRules.noTrap(f.noTrapsNote.orEmpty()).map { "${f.id} (sem armadilha): $it" } else emptyList())
        }
        assertEquals(emptyList(), problems, "${problems.size} problema(s) nas armadilhas:\n" + problems.take(400).joinToString("\n"))
    }

    @Test fun `AC-ACA-19 a introducao da Academia explica o porque de cada parte da ficha`() {
        val text = File(root, "values/strings.xml").readText()
        fun s(name: String) = Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(text)?.groupValues?.get(1)
        val intro = listOf("academy_welcome_openings_body", "academy_welcome_how_body", "academy_welcome_plans_body")
            .map { assertNotNull(s(it), "falta a string $it") }.joinToString(" ").lowercase()
        listOf("por que", "brancas", "pretas", "plano", "estrutura", "armadilha", "variante").forEach {
            assertTrue(it in intro, "a introdução não explica '$it'")
        }
    }

    companion object {
        fun ficha(id: String, pgn: String) = Ficha(
            id, "A00", id, FichaSide.WHITE, 1, 2, pgn, "x".repeat(40), emptyList(), emptyList(), "estrutura", emptyList(), emptyList(), "x",
        )
    }
}

/** Regras objetivas do critério AC-ACA-19. Cada função devolve a lista de problemas (vazia = ok). */
object PlanRules {
    private val GOAL = Regex("""\b(para|porque|pois|mirando|mirar|ameaçando|ameaçar|preparando|prepara|assim|a fim de)\b""", RegexOption.IGNORE_CASE)
    private val CONSEQUENCE = Regex("""\b(senão|sem isso|caso contrário|se (as )?(Pretas|Brancas|o adversário|ele|elas) (ignora|ignorar|ignorarem|deixa|deixar|deixarem|não|nao|demora|demorar|demorarem|esquece)|ou então|ou fica|ou perde|do contrário)\b""", RegexOption.IGNORE_CASE)
    private val SENTENCE = Regex("""(?<=[.!?;])\s+""")
    private val SQUARE = Regex("[a-h][1-8]")
    private const val MAX_ITEM = 260
    private const val MAX_SENTENCE = 170

    /** Termo técnico: precisa de explicação entre parênteses logo depois (até 45 caracteres adiante). */
    private val JARGON = listOf(
        "fianqueto", "fianchetto", "roque", "roquear", "roque grande", "coluna aberta", "coluna semiaberta", "minoria", "ruptura",
        "cravada", "cravar", "garfo", "gambito", "peão isolado", "par de bispos", "peões dobrados", "casa fraca", "posto avançado",
        "contra-jogo", "iniciativa", "ala do rei", "ala da dama", "flanco", "cadeia de peões", "tempo", "diagonal longa",
        "peão passado", "trocar peças", "desenvolver", "desenvolvimento",
    )
    private val JARGON_RE = JARGON.sortedByDescending { it.length }.map { it to Regex("""(?<![\p{L}])${Regex.escape(it)}(?![\p{L}])""", RegexOption.IGNORE_CASE) }


    // ----- #809: estrutura e armadilhas -----
    private const val MAX_FIELD_SENTENCE = 140
    private const val MAX_STRUCTURE = 340
    private const val MAX_TRAP = 340
    private const val MAX_NOTRAP = 300
    private val FIELD_SENTENCE = Regex("""(?<=[.!?])\s+""")
    private val ASKS = Regex("""\b(pede|pedem|exige|exigem|precisa|precisam)\b""", RegexOption.IGNORE_CASE)
    private val WHY = Regex("""\b(porque|pois|por isso|para que|assim)\b""", RegexOption.IGNORE_CASE)
    private val FALLS = Regex("""\b(cai|caem|cair|caiu|caiem)\b""", RegexOption.IGNORE_CASE)
    private val RESULT = Regex("""\b(perde|perdem|perdendo|leva|levam|sofre|sofrem|toma|tomam|recupera|recuperam|ganha|ganham|fica|ficam|mate|prende|prendem|paga|pagam|perda|sai)\b""", RegexOption.IGNORE_CASE)
    private val WATCH = Regex("""\b(vigie|vigiar|cuidado|cuide|evite|atenção|fique de olho|não deixe|não demore)\b""", RegexOption.IGNORE_CASE)

    /** Termos que o texto novo explica entre parênteses (além de [JARGON]). */
    private val JARGON_NEW = listOf(
        "diagonal grande", "coluna [a-h] semiaberta", "coluna [a-h] aberta", "fianchettados", "fianchettado", "maioria", "bispo ruim",
        "tática", "posicional", "centro aberto", "centro fechado", "hipermoderna", "stonewall", "leningrado", "siciliana invertida",
        "compensação", "transposição", "cadeia", "ruptura", "simétrica", "assimétrica", "manobra",
    ).map { it to Regex("""(?<![\p{L}])$it(?![\p{L}])""", RegexOption.IGNORE_CASE) }

    private fun fieldJargon(text: String): List<String> = buildList {
        (JARGON_RE + JARGON_NEW).filter { (_, re) -> re.containsMatchIn(text) }.forEach { (term, re) ->
            val m = re.find(text)!!
            val after = text.substring(m.range.last + 1, minOf(text.length, m.range.last + 46))
            if (!after.contains('(')) add("termo técnico '${m.value.lowercase().ifBlank { term }}' sem explicação entre parênteses")
        }
    }

    private fun shortSentences(text: String, max: Int, maxTotal: Int, maxCount: Int): List<String> = buildList {
        val sentences = text.split(FIELD_SENTENCE).filter { it.isNotBlank() }
        if (sentences.size !in 1..maxCount) add("deveria ter até $maxCount frases, tem ${sentences.size}")
        sentences.filter { it.length > max }.forEach { add("frase longa demais (${it.length} letras): «${it.take(30)}…»") }
        if (text.length > maxTotal) add("texto longo demais (${text.length} letras; máximo $maxTotal)")
    }

    /** ESTRUTURA: diz quais peões nascem, o que a estrutura pede e para quê; frases curtas; termos explicados. */
    fun structure(text: String): List<String> = buildList {
        addAll(shortSentences(text, MAX_FIELD_SENTENCE, MAX_STRUCTURE, 3))
        if (!Regex("""\bpe(ão|ões|oes)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) add("não diz quais peões formam a estrutura (falta a palavra peões)")
        if (!ASKS.containsMatchIn(text)) add("não diz o que a estrutura pede (falta pede, exige, precisa…)")
        if (!WHY.containsMatchIn(text)) add("não diz para que serve (falta porque, para que, assim…)")
        addAll(fieldJargon(text))
    }

    /** Armadilha: diz porque funciona, o que acontece com quem cai; frases curtas; termos explicados. */
    fun trap(text: String): List<String> = buildList {
        addAll(shortSentences(text, MAX_FIELD_SENTENCE, MAX_TRAP, 3))
        if (!FALLS.containsMatchIn(text) || !RESULT.containsMatchIn(text)) add("não diz o que acontece com quem cai (falta «quem cai perde…»)")
        if (!Regex("""\b(porque|pois)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) add("não explica porque a armadilha funciona (falta porque ou pois)")
        addAll(fieldJargon(text))
    }

    /** Ficha sem armadilha: diz porque não há e o que vigiar no lugar. */
    fun noTrap(text: String): List<String> = buildList {
        if (text.isBlank()) { add("nota vazia"); return@buildList }
        addAll(shortSentences(text, MAX_FIELD_SENTENCE, MAX_NOTRAP, 3))
        if (!Regex("""\b(porque|pois)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) add("não explica porque não há armadilha (falta porque ou pois)")
        if (!WATCH.containsMatchIn(text)) add("não diz o que vigiar no lugar da armadilha (falta vigie, cuidado, evite…)")
        addAll(fieldJargon(text))
    }

    fun white(f: Ficha, item: String) = item(f, item, white = true)
    fun black(f: Ficha, item: String) = item(f, item, white = false)

    /** Problemas de todos os planos de um lado, mais o que vale para o lado inteiro. */
    fun side(f: Ficha, items: List<String>, white: Boolean): List<String> = buildList {
        if (items.size !in 2..3) add("deveria ter 2 ou 3 planos, tem ${items.size}")
        items.forEach { addAll(item(f, it, white).map { p -> "«${it.take(48)}…» $p" }) }
        if (items.none { CONSEQUENCE.containsMatchIn(it) }) add("nenhum plano diz o que acontece se o adversário ignorar a ideia")
    }

    private fun item(f: Ficha, text: String, white: Boolean): List<String> = buildList {
        val tokens = tokens(text)
        if (!GOAL.containsMatchIn(text)) add("plano sem objetivo (falta para, porque, mirando, ameaçando…)")
        text.split(SENTENCE).filter { it.isNotBlank() }.forEach { sentence ->
            val sentenceTokens = tokens(sentence)
            val aloneSquares = sentenceTokens.isNotEmpty() && sentenceTokens.all { it.bareSquare && !it.black }
            // A frase de consequência ("Senão, d5 fica livre") só menciona casas; qualquer outra frase com lance precisa do objetivo.
            val consequenceOnly = aloneSquares && CONSEQUENCE.containsMatchIn(sentence)
            if (sentenceTokens.isNotEmpty() && !consequenceOnly && !GOAL.containsMatchIn(sentence)) {
                add("frase com lance sem objetivo na mesma frase: «${sentence.take(40)}»")
            }
            if (sentence.length > MAX_SENTENCE) add("frase longa demais (${sentence.length} letras): «${sentence.take(30)}…»")
        }
        if (text.length > MAX_ITEM) add("plano longo demais (${text.length} letras; máximo $MAX_ITEM)")
        if (tokens.isEmpty()) add("plano sem nenhum lance ou casa concreta")
        val words = wordsOutsideNotation(text)
        if (words < 2 * tokens.size || words < 8) add("é só uma lista de lances ($words palavras para ${tokens.size} lances)")
        if (white) {
            if (tokens.any { it.black }) add("lance preto (com reticências) dentro do plano das Brancas: lado errado")
            if (text.trimStart().startsWith("Quando")) add("plano das Brancas deve ser 'faça X para Y', não 'Quando…'")
        } else {
            if (!text.trimStart().startsWith("Quando as Brancas")) add("falta o formato «Quando as Brancas fazem A, responda B porque C» (começar com 'Quando as Brancas')")
            if (!Regex("""\bresponda\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) add("falta a palavra 'responda'")
            if (tokens.none { it.black }) add("nenhuma resposta preta citada com reticências (...)")
        }
        JARGON_RE.filter { (_, re) -> re.containsMatchIn(text) }.forEach { (term, re) ->
            val m = re.find(text)!!
            val after = text.substring(m.range.last + 1, minOf(text.length, m.range.last + 46))
            if (!after.contains('(')) add("termo técnico '$term' sem explicação entre parênteses")
        }
        addAll(legality(f, tokens, white))
    }

    // ----- notação -----
    private data class Tok(val text: String, val black: Boolean) {
        val clean get() = text.trimEnd('+', '#')
        /** Casa solta ("c3", "d4"): a notação não separa a casa do lance de peão, então só se confere se for lance legal. */
        val bareSquare get() = SQUARE.matches(clean)
    }

    private fun tokens(text: String): List<Tok> {
        val spans = NotationParser.parse(text)
        return spans.filter { it.kind == NotationKind.Move }.map { m ->
            Tok(m.text, spans.any { it.kind == NotationKind.MoveNumber && it.text == "..." && it.end <= m.start && text.substring(it.end, m.start).isBlank() })
        }
    }

    private fun wordsOutsideNotation(text: String): Int {
        var rest = text
        NotationParser.parse(text).sortedByDescending { it.start }.forEach { rest = rest.removeRange(it.start, it.end) }
        return rest.split(Regex("""[^\p{L}]+""")).count { it.length >= 2 }
    }

    private fun english(san: String) = buildString {
        for ((i, c) in san.withIndex()) append(if (i == 0 || san[i - 1] == '=') mapOf('C' to 'N', 'T' to 'R', 'D' to 'Q', 'R' to 'K')[c] ?: c else c)
    }

    private fun forced(fen: String, white: Boolean): String {
        val p = fen.trim().split(Regex("\\s+")).toMutableList()
        if (p[1] != (if (white) "w" else "b")) { p[1] = if (white) "w" else "b"; if (p.size > 3) p[3] = "-" }
        return p.joinToString(" ")
    }

    private fun fensOf(pgn: String): List<String> {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val out = arrayListOf(game.fen())
        for (san in pgn.split(' ').filter { it.isNotBlank() && !it.contains('.') }) {
            val mv = game.parseMove(san) ?: break
            if (!game.applyMove(mv)) break
            out += game.fen()
        }
        return out
    }

    /**
     * Cada lance citado precisa ser legal para o lado certo. Joga-se o plano em ordem a partir do fim da linha principal
     * (o lado é forçado a cada lance); se o lance não couber ali, vale se for legal em alguma posição das linhas da ficha.
     * Casa solta que não é lance legal é só menção a uma casa e não reprova.
     */
    private fun legality(f: Ficha, tokens: List<Tok>, whitePlan: Boolean): List<String> {
        val lines = listOf(f.pgn) + f.variations.map { it.pgn } + f.traps.map { it.pgn }
        val pool = lines.flatMap { fensOf(it) }.distinct()
        var work = fensOf(f.pgn).last()
        val out = ArrayList<String>()
        for (t in tokens) {
            val white = if (whitePlan) true else t.black.not()
            val san = english(t.clean)
            fun parse(fen: String) = ChessGame.fromFen(forced(fen, white)).let { g -> g.parseMove(san)?.let { g to it } }
            val here = parse(work)
            if (here != null) {
                val (g, mv) = here
                if (t.bareSquare && !t.black && g.pieceAt(mv.from)?.lowercaseChar() != 'p') continue
                g.applyMove(mv); work = g.fen()
            } else if (t.bareSquare && !t.black) {
                continue
            } else if (pool.none { parse(it) != null }) {
                out += "lance ilegal para ${if (white) "as Brancas" else "as Pretas"} nesta linha: ${t.text}"
            }
        }
        return out
    }
}

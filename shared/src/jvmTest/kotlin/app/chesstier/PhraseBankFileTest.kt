package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPersona
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.Tone
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.PhraseBankValidator
import app.chesstier.coach.writer.PhraseCoverage
import app.chesstier.coach.writer.SpokenMove
import app.chesstier.coach.writer.SpokenNumber
import app.chesstier.coach.writer.TemplateWriter
import app.chesstier.coach.writer.stripTermMarks
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val bruno = CoachPersona("bruno", "Bruno", feminine = false, voice = CoachVoice())

private fun detailFor(c: Concept?) = when (c) {
    Concept.BOOK_OPENING -> "Italiana"
    Concept.CASTLES -> "curto"
    Concept.ROOK_OPEN_FILE, Concept.SEMI_OPEN_FILE -> "coluna e"
    Concept.PIN -> "absoluta"
    else -> null
}

private fun piecesFor(c: Concept?): List<PieceType> = when (c) {
    Concept.FORK -> listOf(PieceType.KNIGHT, PieceType.ROOK, PieceType.QUEEN)
    Concept.PIN, Concept.SKEWER -> listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.QUEEN)
    Concept.TRADES_WHEN_AHEAD, Concept.DISCOVERED_ATTACK -> listOf(PieceType.BISHOP, PieceType.ROOK)
    Concept.CAPTURES_HANGING -> listOf(PieceType.ROOK)
    else -> listOf(PieceType.KNIGHT)
}

private fun insightWith(ply: Int, isPlayer: Boolean, quality: MoveQuality, concepts: List<ConceptHit>, missed: List<ConceptHit> = emptyList()) =
    MoveInsight(
        ply = ply,
        mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK,
        isPlayer = isPlayer,
        piece = PieceType.KNIGHT,
        from = "g1",
        to = "f3",
        san = "Nf3",
        quality = quality,
        concepts = concepts,
        missed = missed,
        refutation = listOf("d8h4"),
        phase = CoachPhase.OPENING,
    )

private fun hit(c: Concept) = ConceptHit(c, listOf("f3", "d5", "e7"), piecesFor(c), detail = detailFor(c))

/** Uma razão típica para cada chave de EXPLAIN_WHY (a chave "_" não tem razão). */
private fun whyFor(key: String): app.chesstier.coach.explain.MoveExplanation? {
    val ref = { p: PieceType, from: String, to: String -> app.chesstier.coach.explain.MoveRef(p, from, to) }
    return when (key) {
        "REPLY_CAPTURE" -> app.chesstier.coach.explain.MoveExplanation.AllowsReply(ref(PieceType.BISHOP, "b1", "e4"), PieceType.PAWN, null)
        "REPLY_CHECKMATE" -> app.chesstier.coach.explain.MoveExplanation.AllowsReply(ref(PieceType.QUEEN, "h5", "f7"), null, Concept.CHECKMATE)
        "REPLY_FORK" -> app.chesstier.coach.explain.MoveExplanation.AllowsReply(ref(PieceType.KNIGHT, "b5", "c7"), null, Concept.FORK)
        "BETTER" -> app.chesstier.coach.explain.MoveExplanation.BetterWas(ref(PieceType.KNIGHT, "b1", "c3"), Concept.DEVELOPS_MINOR)
        "PLAYER_ONE", "PLAYER_TWO", "OPPONENT_ONE", "OPPONENT_TWO" -> app.chesstier.coach.explain.MoveExplanation.Defends(PieceType.KNIGHT, PieceType.PAWN, "e4")
        else -> null
    }
}

/** Um [UtteranceSpec] típico para (intent, chave) do banco. */
private fun specFor(intent: Intent, key: String, tone: Tone, name: Boolean): UtteranceSpec {
    val recognition = key == TemplateWriter.PIN_RECOGNITION_KEY
    val concept = if (recognition) Concept.PIN else Concept.entries.firstOrNull { it.name == key }
    val focus = concept?.let(::hit)?.let { if (recognition) it.copy(detail = app.chesstier.insight.PIN_RECOGNITION) else it }
    val detail = when (intent) {
        Intent.GAME_OVER -> "$key:xeque-mate"
        Intent.INTRODUCE_KNOWLEDGE, Intent.KNOWLEDGE_MASTERED -> "Peças soltas"
        Intent.TIER_UP -> "Cavalo"
        Intent.PHASE_TIP, Intent.PLAIN_COMMENT -> key.takeIf { it != "_" }
        in TemplateWriter.REVIEW_INTENTS -> key.takeIf { it != "_" }
        else -> null
    }
    val facts = if (intent in TemplateWriter.REVIEW_INTENTS) {
        spokenFacts(SPOKEN_SAMPLES.first()) + mapOf("conceito" to "garfo", "motivo" to "por xeque-mate")
    } else {
        emptyMap()
    }
    return UtteranceSpec(
        why = if (intent == Intent.EXPLAIN_WHY) whyFor(key) else null,
        extraWhy = if (key.endsWith("_TWO")) app.chesstier.coach.explain.MoveExplanation.ControlsSquare(PieceType.KNIGHT, listOf("d5")) else null,
        intent = intent,
        insight = insightWith(9, intent !in setOf(Intent.OPPONENT_INTENT, Intent.OPPONENT_THREAT, Intent.OPPONENT_SLIP) && !key.startsWith("OPPONENT_"), MoveQuality.GOOD, listOfNotNull(focus)),
        focus = focus,
        tone = tone,
        addressByName = name,
        detail = detail,
        facts = facts,
    )
}

/** Lance real (posição antes, UCI, meio-lance, de quem) que alimenta os espaços falados. */
private data class SpokenSample(val fen: String, val uci: String, val ply: Int, val byPlayer: Boolean, val bestUci: String)

private val SPOKEN_SAMPLES = listOf(
    SpokenSample("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", "g1f3", 1, true, "e2e4"),
    SpokenSample("rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", "e4d5", 3, true, "b1c3"),
    SpokenSample("r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 6 5", "e1g1", 23, false, "d2d3"),
    SpokenSample("r3kbnr/pppqpppp/2n5/3p1b2/3P1B2/2N5/PPPQPPPP/R3KBNR w KQkq - 6 5", "e1c1", 24, true, "e1c1"),
    SpokenSample("8/4P3/8/8/8/k7/8/4K3 w - - 0 1", "e7e8q", 80, true, "e1d1"),
    SpokenSample("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1a8", 41, false, "e1d1"),
    SpokenSample("rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq - 0 2", "d8h4", 4, false, "b8c6"),
)

private fun spokenFacts(sample: SpokenSample): Map<String, String> {
    val move = SpokenMove.parse(sample.fen, sample.uci)!!
    val best = SpokenMove.parse(sample.fen, sample.bestUci)!!
    return mapOf(
        "lance" to move.lance(),
        "no_lance" to move.noLance(),
        "melhor" to best.melhor(),
        "numero" to SpokenNumber.of(sample.ply, sample.byPlayer),
    )
}

/** SAN crua, número de lance ("12." / "12..."), símbolos de xeque, mate, captura, roque e anotação. */
private val RAW_NOTATION = Regex(
    """\b\d+\.{1,3}|O-O|[+#]|\b[KQRBN][a-h]?[1-8]?x?[a-h][1-8]\b|\b[a-h]x[a-h][1-8]\b|\?\?|!\?|\?!|\bx\b""",
)

/** Termos falsos para cravada: a peça cravada pode andar pela linha (absoluta) ou sair com custo (relativa). */
private val PIN_FORBIDDEN_TERMS = listOf(
    "não pode se mexer", "não se mexe", "não sai do lugar", "não pode sair do lugar", "do lugar",
    "imóvel", "fica onde está", "sem poder mexer", "fica no lugar", "perdeu a liberdade de se mexer",
    "não sai da casa", "no lugar",
)

/** Lê o banco real do coach (o mesmo arquivo que o app carrega com Res.readBytes). */
abstract class PhraseBankContract(private val persona: CoachPersona) {
    private val bankFile = File("../composeApp/src/commonMain/composeResources/files/coach/${persona.id}/pt-BR.json")
    private val realBank: PhraseBank by lazy { PhraseBank.parse(bankFile.readText()) }

    @Test
    fun fileExistsAndIsValidJson() {
        assertTrue(bankFile.exists(), "não achei ${bankFile.absolutePath}")
        val bank = realBank
        assertEquals(persona.id, bank.coachId)
        assertTrue(bank.size >= 300, "só ${bank.size} frases")
    }

    @Test
    fun pinPhrasesNeverClaimThePieceCannotMove() {
        val forbidden = PIN_FORBIDDEN_TERMS
        val offenders = realBank.entries()
            .filter { it.key == "PIN" || it.key == TemplateWriter.PIN_RECOGNITION_KEY }
            .filter { e -> forbidden.any { e.phrase.text.lowercase().contains(it) } }
            .map { "${it.intent}/${it.key}/${it.tone}: ${it.phrase.text}" }
        assertTrue(offenders.isEmpty(), "Frases de cravada com termos falsos:\n" + offenders.joinToString("\n"))
    }

    @Test
    fun bankPassesTheValidator() {
        val problems = PhraseBankValidator.validate(realBank)
        assertTrue(problems.isEmpty(), "Problemas no banco:\n" + problems.joinToString("\n"))
    }

    @Test
    fun everyRequiredKeyHasAtLeastThreeVariations() {
        for ((intent, key) in PhraseCoverage.required) {
            assertTrue(realBank.all(intent, key).size >= 3, "$intent/$key")
        }
    }

    @Test
    fun everyKeyOfEveryIntentIsReachableAndEveryFileKeyIsKnown() {
        // Não sobra frase em chave que o diretor nunca usa (código morto no banco).
        val usable = PhraseCoverage.required.toSet() + Intent.entries.map { it to "_" } +
            listOf(
                Intent.EXPLAIN_CONCEPT to Concept.MISSED_HANGING.name, // aceito, mas opcional
            )
        val dead = realBank.entries().map { Intent.valueOf(it.intent) to it.key }.toSet()
            .filter { it !in usable && it.second != "_" }
        assertTrue(dead.isEmpty(), "chaves sem uso: $dead")
    }

    @Test
    fun everySpecTheDirectorCanProduceGetsASpecificPhrase() = runTest {
        // Intent x conceito x tom x com/sem nome: sempre sai a frase da chave específica.
        for ((intent, key) in PhraseCoverage.required) {
            for (tone in Tone.entries) {
                for (name in listOf(false, true)) {
                    for (coach in CoachPersonas.all + bruno) {
                        val writer = TemplateWriter(realBank, Random(tone.ordinal * 7 + 1))
                        val spec = specFor(intent, key, tone, name)
                        val text = writer.writeOrNull(spec, WriterContext("Tássio", coach))
                        assertNotNull(text, "sem frase para $intent/$key/$tone")
                        assertEquals("$intent/$key", writer.lastKey, "caiu na geral: $intent/$key/$tone -> $text")
                        assertEquals(name, "Tássio" in text, "nome em $intent/$key: $text")
                        assertTrue("{" !in text && "}" !in text, "espaço sem preencher: $text")
                    }
                }
            }
        }
    }

    @Test
    fun noSlotValueNorPhraseSpeaksRawNotation() = runTest {
        for (sample in SPOKEN_SAMPLES) {
            for ((slot, value) in spokenFacts(sample)) {
                assertNull(RAW_NOTATION.find(value), "valor de {$slot} com notação crua: \"$value\"")
            }
        }
        var rendered = 0
        for (e in realBank.entries()) {
            val raw = stripTermMarks(e.phrase.text)
            assertNull(RAW_NOTATION.find(raw), "frase do banco com notação crua: ${e.intent}/${e.key}: \"$raw\"")
            val single = PhraseBank(persona.id, mapOf(e.intent to mapOf(e.key to mapOf(e.tone to listOf(e.phrase)))))
            val tone = if (e.tone == PhraseBank.GENERIC) Tone.WARM else Tone.valueOf(e.tone)
            for (sample in SPOKEN_SAMPLES) {
                val base = specFor(Intent.valueOf(e.intent), e.key, tone, name = true)
                val spec = base.copy(facts = base.facts + (if (base.facts.isEmpty()) emptyMap() else spokenFacts(sample)))
                val text = TemplateWriter(single, Random(1)).writeOrNull(spec, WriterContext("Tássio", persona)) ?: continue
                rendered++
                assertNull(RAW_NOTATION.find(text), "fala com notação crua: ${e.intent}/${e.key}: \"$text\"")
                assertTrue(!Regex("""(^|[.!?]\s)[a-h][1-8]\b""").containsMatchIn(text), "frase começa por casa: \"$text\"")
            }
        }
        assertTrue(rendered > 500, "só $rendered falas renderizadas")
    }

    @Test
    fun noPhraseOfTheBankSaysJogadorOrBreaksPunctuationWhenThereIsNoName() = runTest {
        // Cada frase do banco, sozinha, para cada tom e coach, sem nome cadastrado (vazio, só espaços ou o "Jogador" antigo).
        var rendered = 0
        for (e in realBank.entries()) {
            val single = PhraseBank(
                persona.id,
                mapOf(e.intent to mapOf(e.key to mapOf(e.tone to listOf(e.phrase)))),
            )
            val tones = if (e.tone == PhraseBank.GENERIC) Tone.entries else listOf(Tone.valueOf(e.tone))
            for (tone in tones) {
                for (name in listOf("", "   ", "Jogador")) {
                    for (coach in CoachPersonas.all + bruno) {
                        val spec = specFor(Intent.valueOf(e.intent), e.key, tone, name = true)
                        val text = TemplateWriter(single, Random(1)).writeOrNull(spec, WriterContext(name, coach)) ?: continue
                        rendered++
                        val where = "${e.intent}/${e.key}/$tone nome='$name': \"$text\" <- \"${e.phrase.text}\""
                        assertTrue("jogador" !in text.lowercase(), where)
                        assertTrue("{" !in text && "}" !in text, where)
                        assertTrue(!Regex("""(^|\s)[,;:.!?]|,\s*[.!?]|,\s*,""").containsMatchIn(stripTermMarks(text)), "pontuação: $where")
                        assertTrue(text.first().isUpperCase() || !text.first().isLetter(), "maiúscula: $where")
                    }
                }
            }
        }
        assertTrue(rendered > 300, "só $rendered frases renderizadas")
    }

    @Test
    fun everySpecGetsASpecificPhraseWithoutNameAndNeverSaysJogador() = runTest {
        for ((intent, key) in PhraseCoverage.required) {
            for (tone in Tone.entries) {
                for (name in listOf("", "Jogador")) {
                    val writer = TemplateWriter(realBank, Random(tone.ordinal + 3))
                    val text = writer.writeOrNull(specFor(intent, key, tone, name = true), WriterContext(name, persona))
                    assertNotNull(text, "sem frase para $intent/$key/$tone")
                    assertEquals("$intent/$key", writer.lastKey, "caiu na geral: $intent/$key/$tone -> $text")
                    assertTrue("Jogador" !in text, "$intent/$key: $text")
                }
            }
        }
    }

    @Test
    fun generalPoolsAreBigEnoughToAvoidRepeatsWhenAConceptRunsOut() {
        for (intent in listOf(Intent.PRAISE, Intent.EXPLAIN_CONCEPT, Intent.OPPONENT_INTENT, Intent.OPPONENT_THREAT, Intent.WARN, Intent.BANTER)) {
            assertTrue(realBank.all(intent, "_").size >= 6, "$intent/_")
        }
    }

    @Test
    fun directorOutputOverARandomGameIsAlwaysCoveredAndNeverRepeatsInTenSpeeches() = runTest {
        for (seed in 1..6) {
            val voice = if (seed % 2 == 0) persona.voice else CoachVoice(warmth = 0.2f, humor = 0.1f, strictness = 0.9f)
            val rnd = Random(seed)
            val director = CommentaryDirector(voice, random = Random(seed + 100))
            val writer = TemplateWriter(realBank, Random(seed + 200))
            val conceptsInMoves = Concept.entries.filter { it != Concept.MISSED_HANGING }
            val spoken = mutableListOf<String>()
            val required = PhraseCoverage.required.toSet()
            var specs = 0
            val recentKeys = ArrayDeque<String>()
            for (ply in 1..400) {
                val isPlayer = ply % 2 == 1
                // Uma partida de verdade tem poucos erros graves; o resto é lance bom.
                val quality = if (rnd.nextInt(6) == 0) MoveQuality.entries.random(rnd) else MoveQuality.GOOD
                val concepts = List(rnd.nextInt(0, 4)) { hit(conceptsInMoves.random(rnd)) }.distinctBy { it.concept }.sortedByDescending { it.weight }
                val missed = if (rnd.nextInt(5) == 0) listOf(hit(listOf(Concept.MISSED_HANGING, Concept.FORK).random(rnd))) else emptyList()
                val insight = insightWith(ply, isPlayer, quality, concepts, missed)
                val spec = director.onMove(insight) ?: continue
                if (spec.intent in PhraseCoverage.catalogIntents) continue // sem frase no banco antigo: catálogo na I4/I5
                specs++
                val text = writer.writeOrNull(spec, WriterContext("Tássio", persona, spoken.takeLast(10).reversed()))
                assertNotNull(text, "sem frase para ${spec.intent}/${spec.focus?.concept}")
                val key = TemplateWriter.keyOf(spec)
                assertTrue(
                    (spec.intent to key) in required || key == "_",
                    "o diretor produziu ${spec.intent}/$key, que não está na lista de cobertura",
                )
                // Cai na frase geral só quando as específicas acabaram de ser usadas (para não repetir).
                if ((spec.intent to key) in required && writer.lastKey != "${spec.intent}/$key") {
                    assertTrue("${spec.intent}/$key" in recentKeys, "caiu na geral sem ter usado a específica: ${spec.intent}/$key")
                }
                recentKeys.addLast(writer.lastKey!!)
                if (recentKeys.size > 10) recentKeys.removeFirst()
                val window = spoken.takeLast(10).map { stripTermMarks(it) }
                assertTrue(stripTermMarks(text) !in window, "repetiu em ${spec.intent}/$key: $text")
                spoken += text
            }
            assertTrue(specs > 30, "partida de teste com poucas falas: $specs")
        }
    }

    @Test
    fun runOfSameSpecDoesNotRepeatInsideTheWindow() = runTest {
        for ((intent, key) in listOf(Intent.PRAISE to "FORK", Intent.EXPLAIN_CONCEPT to "DEVELOPS_MINOR", Intent.OPPONENT_INTENT to "CONTROLS_CENTER")) {
            val writer = TemplateWriter(realBank, Random(5))
            val spoken = mutableListOf<String>()
            repeat(8) {
                val text = writer.write(specFor(intent, key, Tone.WARM, false), WriterContext("Tássio", persona, spoken.takeLast(10).reversed()))!!
                assertTrue(text !in spoken.takeLast(10), "repetiu $text em $intent/$key")
                spoken += text
            }
        }
    }

    @Test
    fun prints10SampleSpeeches() = runTest {
        val writer = TemplateWriter(realBank, Random(42))
        val samples = listOf(
            Intent.START to "_", Intent.EXPLAIN_CONCEPT to "DEVELOPS_MINOR", Intent.PRAISE to "CAPTURES_HANGING",
            Intent.WARN to "HANGS_PIECE", Intent.OPPONENT_INTENT to "CONTROLS_CENTER", Intent.PRAISE to "FORK",
            Intent.TEACH to "_", Intent.OPPONENT_THREAT to "CHECK", Intent.BANTER to "_", Intent.GAME_OVER to "vitoria",
        )
        for ((i, s) in samples.withIndex()) {
            val text = writer.write(specFor(s.first, s.second, Tone.WARM, i % 3 == 0), WriterContext("Tássio", persona))!!
            println("AMOSTRA ${s.first}/${s.second}: $text")
            assertNotEquals("", text)
        }
    }

    @Test
    fun noNetworkClassesAreNeededToWrite() = runTest {
        // O redator só usa o banco em memória: nenhuma chamada de rede (o teste roda sem rede e sem engine).
        val text = TemplateWriter(realBank, Random(1)).write(specFor(Intent.START, "_", Tone.WARM, true), WriterContext("Tássio", persona))
        assertTrue(!text.isNullOrBlank())
    }

    // --- #76: o banco comunica a intenção do lance, não narra a posição ---

    // Espaços de conteúdo; `{g:a|o}` é só concordância e conta como texto falado.
    private val slotToken = Regex("""\{(?!g:)[^{}]*}""")
    private val fillerWords = setOf("em", "de", "para", "a", "o", "e", "no", "na", "olhe", "veja")
    private val forbiddenPhrasing = listOf(
        Regex("""^\{[a-z0-9_]+} em \{casa2?}\."""),
        Regex("""de \{casa} para \{casa2}"""),
        Regex("""^Xeque de \{peca_art} em \{casa}"""),
        Regex("""^Você moveu""", RegexOption.IGNORE_CASE),
        Regex("""faz sentido""", RegexOption.IGNORE_CASE),
        Regex("""lance tranquilo""", RegexOption.IGNORE_CASE),
        // Só avaliam, sem dizer para que o lance serve.
        Regex("""lance sólido""", RegexOption.IGNORE_CASE),
        Regex("""lance preciso""", RegexOption.IGNORE_CASE),
        Regex("""^Esse lance eu respeito\.$"""),
        Regex("""posição segue equilibrada""", RegexOption.IGNORE_CASE),
        Regex("""^Entendi a ideia\. Vamos ver como continua\.$"""),
        Regex("""^Posição sólida\."""),
        Regex("""^Mais um passo do meu plano\.$"""),
        Regex("""vai passear""", RegexOption.IGNORE_CASE),
    )

    private fun sentences(text: String) = stripTermMarks(text).split(Regex("""(?<=[.!?])\s+""")).filter { it.isNotBlank() }

    @Test
    fun noPhraseOnlyNarratesWherePieceWent() {
        val offenders = realBank.entries().flatMap { e ->
            val text = e.phrase.text
            val byPattern = forbiddenPhrasing.filter { it.containsMatchIn(text) }.map { "${e.intent}/${e.key}: $text" }
            val byPositionOnlySentence = sentences(text).filter { sentence ->
                val words = slotToken.replace(sentence, " ").lowercase().split(Regex("""[^\p{L}]+""")).filter { it.isNotBlank() }
                sentence.contains(slotToken) && words.all { it in fillerWords }
            }.map { "${e.intent}/${e.key}: só posição em \"$it\"" }
            byPattern + byPositionOnlySentence
        }
        assertTrue(offenders.isEmpty(), "Frases descritivas:\n" + offenders.joinToString("\n"))
    }

    @Test
    fun openingsAreVariedWithinEachKey() {
        val problems = realBank.entries().groupBy { it.intent to it.key }.flatMap { (id, list) ->
            list.groupBy { e ->
                stripTermMarks(e.phrase.text).lowercase().split(Regex("""[^\p{L}{}_0-9]+""")).filter { it.isNotBlank() }.take(3).joinToString(" ")
            }.filter { it.value.size > 2 }.map { "${id.first}/${id.second}: \"${it.key}\" x${it.value.size}" }
        }
        assertTrue(problems.isEmpty(), "Aberturas repetidas (máx. 2 por chave):\n" + problems.joinToString("\n"))
    }

    // --- #89: o banco inteiro renderizado com posições reais ---

    private val realPositions = listOf(
        "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1" to "e2e4",
        "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4" to "e1g1",
        "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3" to "f1b5",
        "rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2" to "e4d5",
        "r3k3/8/4N3/8/8/8/8/4K3 w q - 0 1" to "e6c7",
        "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1" to "a1a8",
        "r3k2r/pp3ppp/8/8/8/8/PP3PPP/R3K2R w KQkq - 0 1" to "a1d1",
        "rnbqkbnr/ppp1pppp/8/3p4/4P1Q1/8/PPPP1PPP/RNB1KBNR b KQkq - 1 2" to "c8g4",
    )
    private val sanLike = listOf(
        Regex("""\b[KQRBN][a-h]?x?[a-h][1-8]\b"""), Regex("""\bO-O(-O)?\b"""), Regex("""\b[a-h]x[a-h][1-8]"""),
    )
    private val square = Regex("""\b[a-h][1-8]\b""")

    @Test
    fun wholeBankRendersOverRealPositionsWithoutSanMoveNumbersOrLiteralSlots() = runTest {
        val insights = realPositions.map { (fen, uci) -> InsightBuilder.build(fen, uci, isPlayer = true, ply = 9) }
        var rendered = 0
        for (e in realBank.entries()) {
            val single = PhraseBank(persona.id, mapOf(e.intent to mapOf(e.key to mapOf(e.tone to listOf(e.phrase)))))
            val intent = Intent.valueOf(e.intent)
            for (base in insights) {
                val insight = base.copy(isPlayer = intent !in setOf(Intent.OPPONENT_INTENT, Intent.OPPONENT_THREAT, Intent.OPPONENT_SLIP))
                val focus = insight.concepts.firstOrNull { it.concept.name == e.key }
                val detail = when (intent) {
                    Intent.GAME_OVER -> "${e.key}:xeque-mate"
                    Intent.INTRODUCE_KNOWLEDGE, Intent.KNOWLEDGE_MASTERED -> "Peças soltas"
                    Intent.TIER_UP -> "Cavalo"
                    Intent.PHASE_TIP, Intent.PLAIN_COMMENT -> e.key.takeIf { it != "_" }
                    else -> null
                }
                val spec = UtteranceSpec(intent, insight = insight, focus = focus, tone = Tone.WARM, addressByName = true, detail = detail)
                val text = TemplateWriter(single, Random(1)).writeOrNull(spec, WriterContext("Tássio", persona)) ?: continue
                rendered++
                val spoken = stripTermMarks(text)
                val where = "${e.intent}/${e.key}: \"$spoken\" <- \"${e.phrase.text}\""
                assertTrue("{" !in spoken && "}" !in spoken, "slot literal: $where")
                assertTrue(sanLike.none { it.containsMatchIn(spoken) }, "SAN: $where")
                assertTrue(!square.replace(spoken, "").any { it.isDigit() }, "número de lance: $where")
            }
        }
        assertTrue(rendered > 300, "só $rendered renderizações")
    }

    @Test
    fun noPhraseMentionsOtherCoachesOrBreaksTheCoachGender() {
        val others = CoachPersonas.all.filter { it.id != persona.id }.map { it.name }
        val offenders = realBank.entries().filter { e ->
            others.any { Regex("""\b$it\b""", RegexOption.IGNORE_CASE).containsMatchIn(e.phrase.text) } ||
                (!persona.feminine && Regex("""\b(sozinha|cansada|animada|preparada|nervosa|orgulhosa)\b""", RegexOption.IGNORE_CASE).containsMatchIn(e.phrase.text))
        }.map { "${it.intent}/${it.key}: ${it.phrase.text}" }
        assertTrue(offenders.isEmpty(), "Falas que citam outro coach ou usam outro gênero:\n" + offenders.joinToString("\n"))
    }

    @Test
    fun reviewSpeechesComeFromTheBankInLiaTone() = runTest {
        val writer = TemplateWriter(realBank, Random(3))
        val ctx = WriterContext("", CoachPersonas.Lia)
        val missed = UtteranceSpec(Intent.REVIEW_MOMENT, detail = "player_missed", facts = mapOf("lance" to "o lance do peão para e4", "no_lance" to "no lance do peão para e4", "melhor" to "cavalo para f3", "conceito" to "garfo"))
        val text = assertNotNull(writer.writeOrNull(missed, ctx))
        assertEquals("REVIEW_MOMENT/player_missed", writer.lastKey)
        assertTrue("peão para e4" in text && "cavalo para f3" in text && "garfo" in text, text)
        assertTrue(text.split(Regex("""[.!?]""")).filter { it.isNotBlank() }.size <= 3 && PhraseBankValidator.wordCount(text) <= 15 + 6, text)

        // Sem melhor lance nem conceito, as frases que precisam deles saem de cena e a chave segue válida.
        val slip = UtteranceSpec(Intent.REVIEW_MOMENT, detail = "opp_slip", facts = mapOf("lance" to "o lance do peão para g4", "no_lance" to "no lance do peão para g4"))
        repeat(10) {
            val t = assertNotNull(TemplateWriter(realBank, Random(it)).writeOrNull(slip, ctx))
            assertTrue("cavalo para f3" !in t && "{" !in t, t)
        }

        // Sem motivo, nenhuma fala de resultado diz "por" solto.
        repeat(10) {
            val t = assertNotNull(TemplateWriter(realBank, Random(it)).writeOrNull(UtteranceSpec(Intent.REVIEW_RESULT, detail = "empate"), ctx))
            assertTrue("{" !in t && "  " !in t, t)
        }
    }

    @Test
    fun noRawAlgebraicNotationOutsideSlots() {
        val raw = listOf(
            Regex("""\b[a-h][1-8]\b"""), Regex("""\b[KQRBN][a-h]?x?[a-h][1-8]\b"""),
            Regex("""\bO-O(-O)?\b"""), Regex("""\b[a-h]x[a-h]\b"""), Regex("""[()]"""), Regex("""\b[A-Z]{3,}\b"""),
        )
        val offenders = realBank.entries().mapNotNull { e ->
            val outside = slotToken.replace(stripTermMarks(e.phrase.text), " ")
            if (raw.any { it.containsMatchIn(outside) }) "${e.intent}/${e.key}: ${e.phrase.text}" else null
        }
        assertTrue(offenders.isEmpty(), "Notação crua ou sigla:\n" + offenders.joinToString("\n"))
    }
}

class LiaPhraseBankFileTest : PhraseBankContract(CoachPersonas.Lia)

class PhaelPhraseBankFileTest : PhraseBankContract(CoachPersonas.Phael)

class RegisteredCoachBanksTest {
    @Test
    fun everyRegisteredCoachHasABankFileNamedAfterIt() {
        for (coach in CoachPersonas.all) {
            val file = File("../composeApp/src/commonMain/composeResources/files/coach/${coach.id}/pt-BR.json")
            assertTrue(file.exists(), "sem banco de frases para '${coach.id}': ${file.absolutePath}")
            assertEquals(coach.id, PhraseBank.parse(file.readText()).coachId)
            assertTrue(PhraseBankValidator.validate(PhraseBank.parse(file.readText())).isEmpty(), "banco inválido: ${coach.id}")
        }
    }
}

package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPersona
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.Tone
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.PhraseBankValidator
import app.chesstier.coach.writer.Pecas
import app.chesstier.coach.writer.TemplateWriter
import app.chesstier.coach.writer.stripTermMarks
import app.chesstier.coach.writer.termMarks
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PIN_ABSOLUTE
import app.chesstier.insight.PIN_RECOGNITION
import app.chesstier.insight.PieceType
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val sarah = CoachPersonas.Sarah
private val bruno = CoachPersona("bruno", "Bruno", feminine = false, voice = CoachVoice())

private fun insight(piece: PieceType = PieceType.KNIGHT, to: String = "f3") = MoveInsight(
    ply = 3, mover = Side.WHITE, isPlayer = true, piece = piece, from = "g1", to = to, san = "Nf3",
    quality = MoveQuality.GOOD, concepts = emptyList(), missed = emptyList(), refutation = null, phase = CoachPhase.OPENING,
)

private fun spec(
    intent: Intent,
    concept: Concept? = null,
    pieces: List<PieceType> = emptyList(),
    squares: List<String> = emptyList(),
    detail: String? = null,
    tone: Tone = Tone.NEUTRAL,
    name: Boolean = false,
    mover: PieceType = PieceType.KNIGHT,
) = UtteranceSpec(
    intent = intent,
    insight = insight(mover),
    focus = concept?.let { ConceptHit(it, squares, pieces, detail = detail) },
    tone = tone,
    addressByName = name,
)

private fun bank(json: String) = PhraseBank.parse(json)

private fun ctx(coach: CoachPersona = sarah, recent: List<String> = emptyList()) = WriterContext("Tássio", coach, recent)

class PecasTest {
    @Test
    fun agreementForEveryPiece() {
        val esperado = mapOf(
            PieceType.PAWN to listOf("peão", "o peão", "seu peão", "meu peão"),
            PieceType.KNIGHT to listOf("cavalo", "o cavalo", "seu cavalo", "meu cavalo"),
            PieceType.BISHOP to listOf("bispo", "o bispo", "seu bispo", "meu bispo"),
            PieceType.ROOK to listOf("torre", "a torre", "sua torre", "minha torre"),
            PieceType.QUEEN to listOf("dama", "a dama", "sua dama", "minha dama"),
            PieceType.KING to listOf("rei", "o rei", "seu rei", "meu rei"),
        )
        assertEquals(PieceType.entries.toSet(), esperado.keys)
        for ((p, formas) in esperado) {
            assertEquals(formas, listOf(Pecas.nome(p), Pecas.artigo(p), Pecas.seu(p), Pecas.meu(p)), "$p")
        }
    }

    @Test
    fun listsAndPlurals() {
        assertEquals("a torre", Pecas.lista(listOf(PieceType.ROOK)))
        assertEquals("a torre e a dama", Pecas.lista(listOf(PieceType.ROOK, PieceType.QUEEN)))
        assertEquals("o cavalo, a torre e a dama", Pecas.lista(listOf(PieceType.KNIGHT, PieceType.ROOK, PieceType.QUEEN)))
        assertEquals("as duas torres", Pecas.lista(listOf(PieceType.ROOK, PieceType.ROOK)))
        assertEquals("seus dois bispos e sua dama", Pecas.lista(listOf(PieceType.BISHOP, PieceType.BISHOP, PieceType.QUEEN), Pecas.Forma.SEU))
        assertEquals("minhas duas damas", Pecas.lista(listOf(PieceType.QUEEN, PieceType.QUEEN), Pecas.Forma.MEU))
    }
}

class TermMarksTest {
    @Test
    fun marksAreStrippedAndListed() {
        val text = "Boa! Um [[garfo]] e uma [[peça solta]]."
        assertEquals("Boa! Um garfo e uma peça solta.", stripTermMarks(text))
        assertEquals(listOf("garfo", "peça solta"), termMarks(text))
    }
}

class PhraseBankParseTest {
    @Test
    fun parsesShorthandToneObjectsAndTags() {
        val b = bank("""{"coach":"x","frases":{"PRAISE":{"_":["Oi.","@funny @warm Olá!"],"FORK":{"WARM":["Garfo."],"_":["Fork."]}}}}""")
        assertEquals(setOf("funny", "warm"), b.all(Intent.PRAISE, "_")[1].tags)
        assertEquals(listOf("Garfo.", "Fork."), b.variations(Intent.PRAISE, "FORK", Tone.WARM).map { it.text })
        assertEquals(listOf("Fork."), b.variations(Intent.PRAISE, "FORK", Tone.STERN).map { it.text })
        assertEquals(4, b.size)
    }

    @Test
    fun invalidJsonFails() {
        assertFailsWith<Exception> { bank("{ isto não é json") }
        assertFailsWith<IllegalArgumentException> { bank("""{"coach":"x"}""") }
        assertFailsWith<IllegalArgumentException> { bank("""{"coach":"x","frases":{"PRAISE":{"_":["@bobo Oi."]}}}""") }
    }

    @Test
    fun validatorCatchesUnknownSlotsAndLongPhrases() {
        val b = bank(
            """{"coach":"x","frases":{"RESUME":{"_":["Oi {inexistente}.","palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra palavra.", "Uma fala instrutiva de vinte palavras ou mais, que explica o porquê do lance, o plano por trás dele e o que isso lembra num final clássico.","Marca [[aberta."]}}}""",
        )
        val problems = PhraseBankValidator.validate(b, required = listOf(Intent.RESUME to "_", Intent.TAKEBACK to "_"))
        assertTrue(problems.any { "inexistente" in it }, problems.toString())
        assertTrue(problems.any { "palavras" in it }, problems.toString())
        assertTrue(problems.any { "marcação" in it }, problems.toString())
        assertTrue(problems.any { "TAKEBACK" in it && "variações" in it }, problems.toString())
    }
}

class TemplateWriterTest {
    private val agreementBank = bank(
        """{"coach":"x","frases":{"PRAISE":{"_":["{peca}|{peca_art}|{seu_peca}|{meu_peca}"],
          "FORK":["{peca_art} ataca {alvos}; {seus_alvos}; {meus_alvos} em {casa}."]},
          "START":{"_":["{g:Pronta|Pronto} e {g:animada|animado}."]}}}""",
    )

    @Test
    fun slotsAgreeWithPieceGender() = runTest {
        for (p in PieceType.entries) {
            val w = TemplateWriter(agreementBank, Random(1))
            val text = w.write(spec(Intent.PRAISE, mover = p), ctx())
            assertEquals("${Pecas.nome(p).replaceFirstChar { it.uppercase() }}|${Pecas.artigo(p)}|${Pecas.seu(p)}|${Pecas.meu(p)}", text)
        }
    }

    @Test
    fun coachGenderChangesOnlyTheCoachWords() = runTest {
        val fem = TemplateWriter(agreementBank, Random(1)).write(UtteranceSpec(Intent.START), ctx(sarah))
        val masc = TemplateWriter(agreementBank, Random(1)).write(UtteranceSpec(Intent.START), ctx(bruno))
        assertEquals("Pronta e animada.", fem)
        assertEquals("Pronto e animado.", masc)
    }

    @Test
    fun forkFillsAttackerAndTargets() = runTest {
        val s = spec(Intent.PRAISE, Concept.FORK, pieces = listOf(PieceType.KNIGHT, PieceType.ROOK, PieceType.QUEEN), squares = listOf("c7", "a8", "e8"))
        val text = TemplateWriter(agreementBank, Random(1)).write(s, ctx())
        assertEquals("O cavalo ataca a torre e a dama; sua torre e sua dama; minha torre e minha dama em c7.", text)
    }

    @Test
    fun missingSlotSkipsThePhraseAndFallsBackToGeneric() = runTest {
        // FORK sem alvos: a frase específica não tem como ser escrita; usa a geral da intenção.
        val s = spec(Intent.PRAISE, Concept.FORK, pieces = listOf(PieceType.KNIGHT))
        val w = TemplateWriter(agreementBank, Random(1))
        val text = w.write(s, ctx())
        assertEquals("Cavalo|o cavalo|seu cavalo|meu cavalo", text)
        assertEquals("PRAISE/_", w.lastKey)
    }

    @Test
    fun fallsBackToBasicWriterWhenBankHasNothing() = runTest {
        val w = TemplateWriter(bank("""{"coach":"x","frases":{}}"""), Random(1))
        assertNull(w.writeOrNull(UtteranceSpec(Intent.TAKEBACK), ctx()))
        val text = w.write(UtteranceSpec(Intent.TAKEBACK), ctx())
        assertNotNull(text)
        assertTrue(text.isNotBlank())
    }

    private val nameBank = bank(
        """{"coach":"x","frases":{"PRAISE":{"_":["Boa, {nome}.","Muito bem.","Ótimo lance.","Isso aí.","Excelente."]}}}""",
    )

    @Test
    fun nameOnlyWhenAddressed() = runTest {
        repeat(40) { seed ->
            val w = TemplateWriter(nameBank, Random(seed))
            val without = w.write(UtteranceSpec(Intent.PRAISE, addressByName = false), ctx())!!
            assertTrue("Tássio" !in without, without)
            val with = TemplateWriter(nameBank, Random(seed)).write(UtteranceSpec(Intent.PRAISE, addressByName = true), ctx())!!
            assertTrue("Tássio" in with, with)
        }
    }

    @Test
    fun namePrefixIsAddedWhenNoVariationHasIt() = runTest {
        val b = bank("""{"coach":"x","frases":{"PRAISE":{"_":["Muito bem."]}}}""")
        assertEquals("Tássio, muito bem.", TemplateWriter(b, Random(1)).write(UtteranceSpec(Intent.PRAISE, addressByName = true), ctx()))
    }

    @Test
    fun sentencesStartWithCapitalLetters() = runTest {
        val b = bank("""{"coach":"x","frases":{"PRAISE":{"_":["{seu_peca} entrou. {meu_peca} saiu! [[garfo]] é isso."]}}}""")
        val text = TemplateWriter(b, Random(1)).write(spec(Intent.PRAISE, mover = PieceType.QUEEN), ctx())
        assertEquals("Sua dama entrou. Minha dama saiu! [[Garfo]] é isso.", text)
    }

    @Test
    fun sameTextNeverRepeatsInsideTheWindow() = runTest {
        val phrases = (1..12).joinToString(",") { "\"Frase número $it.\"" }
        val b = bank("""{"coach":"x","frases":{"PRAISE":{"_":[$phrases]}}}""")
        val w = TemplateWriter(b, Random(7))
        val out = mutableListOf<String>()
        repeat(100) {
            // Como o facade: as últimas falas, a mais recente primeiro.
            out += w.write(UtteranceSpec(Intent.PRAISE), ctx(recent = out.takeLast(10).reversed()))!!
        }
        for (i in out.indices) {
            for (j in maxOf(0, i - 10) until i) assertNotEquals(out[j], out[i], "repetiu nas falas $j e $i")
        }
    }

    @Test
    fun recentFeedFromTheContextIsAvoidedToo() = runTest {
        val b = bank("""{"coach":"x","frases":{"PRAISE":{"_":["Um.","Dois.","Três."]}}}""")
        repeat(30) { seed ->
            val text = TemplateWriter(b, Random(seed)).write(UtteranceSpec(Intent.PRAISE), ctx(recent = listOf("Um.", "Dois.")))
            assertEquals("Três.", text)
        }
    }

    @Test
    fun whenEverythingWasSaidItReusesTheOldestInsteadOfStayingSilent() = runTest {
        val b = bank("""{"coach":"x","frases":{"PRAISE":{"_":["Um.","Dois."]}}}""")
        val w = TemplateWriter(b, Random(3))
        val out = (1..6).map { w.write(UtteranceSpec(Intent.PRAISE), ctx())!! }
        assertEquals(6, out.size)
        // Alterna sempre entre as duas (a mais antiga volta primeiro).
        for (i in 1 until out.size) assertNotEquals(out[i - 1], out[i])
    }

    @Test
    fun toneAndVoiceWeightTheTaggedVariations() = runTest {
        val b = bank("""{"coach":"x","frases":{"RESUME":{"_":["@funny Piada.","@dry Seca.","Neutra."]}}}""")
        suspend fun count(tone: Tone, voice: CoachVoice, text: String): Int {
            val persona = CoachPersona("x", "X", true, voice)
            var n = 0
            for (seed in 0 until 600) {
                val out = TemplateWriter(b, Random(seed)).write(UtteranceSpec(Intent.RESUME, tone = tone), WriterContext("T", persona))
                if (out == text) n++
            }
            return n
        }
        val playful = count(Tone.PLAYFUL, CoachVoice(humor = 0.9f), "Piada.")
        val neutral = count(Tone.NEUTRAL, CoachVoice(warmth = 0.1f, humor = 0.1f), "Piada.")
        assertTrue(playful > neutral * 2, "playful=$playful neutral=$neutral")
        val dry = count(Tone.NEUTRAL, CoachVoice(warmth = 0.1f, humor = 0.1f), "Seca.")
        assertTrue(dry > neutral, "dry=$dry piada=$neutral")
    }

    @Test
    fun bankLoadingWriterLoadsLazilyOncePerCoachAndFallsBack() = runTest {
        var loads = 0
        val w = BankLoadingWriter(Random(1)) { id ->
            loads++
            if (id == "sarah") nameBank else null
        }
        assertEquals(0, loads)
        val a = w.write(UtteranceSpec(Intent.PRAISE), ctx(sarah))
        w.write(UtteranceSpec(Intent.PRAISE), ctx(sarah))
        assertEquals(1, loads)
        assertNotNull(a)
        // Coach sem banco: o redator provisório responde.
        val b = w.write(UtteranceSpec(Intent.TAKEBACK), ctx(bruno))
        assertNotNull(b)
        w.write(UtteranceSpec(Intent.TAKEBACK), ctx(bruno))
        assertEquals(2, loads)
    }

    @Test
    fun bankLoadingWriterSurvivesLoadErrors() = runTest {
        val w = BankLoadingWriter(Random(1)) { error("sem recurso") }
        assertNotNull(w.write(UtteranceSpec(Intent.START), ctx()))
    }
}

class NamelessPlayerTest {
    private val vocativeBank = bank(
        """{"coach":"x","frases":{"PRAISE":{"PIN":["@funny Gostei da cravada, {nome}. Estou {g:amarrada|amarrado}."],
          "FORK":["Que garfo, {nome}!","Parabéns, {nome}, que final!"],
          "_":["{nome}, boa jogada.","Lance seguro."]}}}""",
    )

    private suspend fun say(name: String, concept: Concept?, bank: PhraseBank = vocativeBank, seed: Int = 1): String? =
        TemplateWriter(bank, Random(seed)).writeOrNull(spec(Intent.PRAISE, concept, name = true), WriterContext(name, sarah))

    @Test
    fun blankOrDefaultNameMeansNoVocativeAndCorrectPunctuation() = runTest {
        for (name in listOf("", "   ", "Jogador", " jogador ")) {
            assertEquals("Gostei da cravada. Estou amarrada.", say(name, Concept.PIN), "nome='$name'")
            assertEquals("Que garfo!", say(name, Concept.FORK, bank(
                """{"coach":"x","frases":{"PRAISE":{"FORK":["Que garfo, {nome}!"]}}}""",
            )), "nome='$name'")
            assertEquals("Parabéns, que final!", say(name, Concept.FORK, bank(
                """{"coach":"x","frases":{"PRAISE":{"FORK":["Parabéns, {nome}, que final!"]}}}""",
            )), "nome='$name'")
            assertEquals("Boa jogada.", say(name, Concept.CHECK, bank(
                """{"coach":"x","frases":{"PRAISE":{"_":["{nome}, boa jogada."]}}}""",
            )), "nome='$name'")
        }
    }

    @Test
    fun aPhraseThatCannotLoseTheNameWithoutBreakingIsSkipped() = runTest {
        val b = bank("""{"coach":"x","frases":{"PRAISE":{"_":["{nome} sabe jogar.","Lance seguro."]}}}""")
        repeat(5) { assertEquals("Lance seguro.", say("", null, b, seed = it)) }
    }

    @Test
    fun aRegisteredNameIsStillUsed() = runTest {
        val b = bank("""{"coach":"x","frases":{"PRAISE":{"PIN":["Gostei da cravada, {nome}."]}}}""")
        assertEquals("Gostei da cravada, Tássio.", say("Tássio", Concept.PIN, b))
    }

    @Test
    fun basicWriterDoesNotStartWithAComma() = runTest {
        val basic = BasicCoachWriter()
        val s = UtteranceSpec(Intent.TAKEBACK, addressByName = true)
        for (name in listOf("", "Jogador")) {
            assertEquals("Sem problemas. Pense de novo com calma.", basic.write(s, WriterContext(name, sarah)))
        }
        assertEquals("Tássio, sem problemas. Pense de novo com calma.", basic.write(s, WriterContext("Tássio", sarah)))
    }

    @Test
    fun bankLoadingWriterWarnsOnceWhenACoachHasNoBank() = runTest {
        val warnings = mutableListOf<String>()
        val w = BankLoadingWriter(Random(1), warn = { warnings += it }) { id -> if (id == "sarah") vocativeBank else null }
        w.write(UtteranceSpec(Intent.PRAISE), WriterContext("", sarah))
        assertTrue(warnings.isEmpty(), "sarah tem banco: $warnings")
        repeat(3) { assertNotNull(w.write(UtteranceSpec(Intent.TAKEBACK), WriterContext("", bruno))) }
        assertEquals(1, warnings.size, warnings.toString())
        assertTrue("bruno" in warnings.single(), warnings.single())
    }

    @Test
    fun bankLoadingWriterWarnsWhenTheBankFailsToLoad() = runTest {
        val warnings = mutableListOf<String>()
        val w = BankLoadingWriter(Random(1), warn = { warnings += it }) { error("sem recurso") }
        assertNotNull(w.write(UtteranceSpec(Intent.START), WriterContext("", sarah)))
        assertEquals(1, warnings.size, warnings.toString())
    }

    @Test
    fun capitalizeSentencesCapitalizesWordsButNeverASquareAtTheStart() {
        assertEquals("O cavalo vai. Torre para e1!", TemplateWriter.capitalizeSentences("o cavalo vai. torre para e1!"))
        // "A3 resolvia." seria lido como outra coisa: casa no começo da frase fica como está.
        assertEquals("a3 resolvia.", TemplateWriter.capitalizeSentences("a3 resolvia."))
        assertEquals("Foi bom. e5 era melhor. Depois, c3.", TemplateWriter.capitalizeSentences("foi bom. e5 era melhor. depois, c3."))
        assertEquals("a3", TemplateWriter.capitalizeSentences("a3"))
        // Palavra que só começa como casa continua capitalizada.
        assertEquals("A3x vem. Dama ataca.", TemplateWriter.capitalizeSentences("a3x vem. dama ataca."))
        assertEquals("Abriu o jogo.", TemplateWriter.capitalizeSentences("abriu o jogo."))
    }
}


class PinRecognitionPhraseTest {
    private val full = bank(
        """{"coach":"x","frases":{"EXPLAIN_CONCEPT":{
          "PIN":["Cravada com ganho."],
          "PIN_RECOGNITION":["Cravada absoluta, sem ganho."]}}}""",
    )
    private val withoutRecognition = bank("""{"coach":"x","frases":{"EXPLAIN_CONCEPT":{"PIN":["Cravada com ganho."]}}}""")

    private fun pin(detail: String?) = spec(Intent.EXPLAIN_CONCEPT, Concept.PIN, detail = detail)

    private suspend fun say(b: PhraseBank, detail: String?) = TemplateWriter(b, Random(1)).writeOrNull(pin(detail), ctx())

    @Test
    fun recognitionOnlyPinUsesTheDedicatedKey() = runTest {
        assertEquals("PIN_RECOGNITION", TemplateWriter.keyOf(pin(PIN_RECOGNITION)))
        assertEquals("Cravada absoluta, sem ganho.", say(full, PIN_RECOGNITION))
    }

    @Test
    fun otherPinsKeepTheConceptKey() = runTest {
        for (detail in listOf(null, PIN_ABSOLUTE, "relativa")) {
            assertEquals("PIN", TemplateWriter.keyOf(pin(detail)))
            assertEquals("Cravada com ganho.", say(full, detail))
        }
    }

    @Test
    fun fallsBackToPinWhenTheBankHasNoRecognitionKey() = runTest {
        assertEquals("Cravada com ganho.", say(withoutRecognition, PIN_RECOGNITION))
    }

    @Test
    fun repeatsTheDedicatedPhraseInsteadOfFallingToPinPraiseWhenAllWereSpokenRecently() = runTest {
        val writer = TemplateWriter(full, Random(1))
        repeat(5) { assertEquals("Cravada absoluta, sem ganho.", writer.writeOrNull(pin(PIN_RECOGNITION), ctx())) }
    }

    @Test
    fun validatorAcceptsTheKeyAndRequiresItsVariations() {
        val ok = PhraseBankValidator.validate(full, emptyList())
        assertTrue(ok.none { "chave desconhecida" in it }, ok.toString())
        val required = listOf(Intent.EXPLAIN_CONCEPT to "PIN_RECOGNITION")
        assertTrue(PhraseBankValidator.validate(full, required).any { "PIN_RECOGNITION" in it })
    }
}

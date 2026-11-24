package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPersona
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.explain.MoveRef
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.CatalogWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val tutor = CoachPersona("sarah", "Sarah", feminine = true, voice = CoachVoice())
private val ctx = WriterContext("Tássio", tutor)

private fun insight(ply: Int, piece: PieceType = PieceType.KNIGHT, to: String = "f7", san: String = "Nf7") = MoveInsight(
    ply = ply, mover = Side.WHITE, isPlayer = true, piece = piece, from = "g5", to = to, san = san,
    quality = MoveQuality.GOOD, concepts = emptyList(), missed = emptyList(), refutation = null, phase = CoachPhase.MIDDLEGAME,
)

private fun fork(ply: Int, event: CommentaryEvent? = CommentaryEvent.T1) = UtteranceSpec(
    Intent.PRAISE, insight(ply), ConceptHit(Concept.FORK, squares = listOf("e5"), pieces = listOf(PieceType.KNIGHT)), event = event,
)

private const val CATALOG = """{"coach":"sarah","frases":{},
 "eventos":[
  {"id":"TATICA.garfo.1","texto":"Garfo: uma peça só ataca duas ao mesmo tempo, e você viu."},
  {"id":"TATICA.garfo.2","texto":"Isso é um [[garfo]]: dois alvos, um golpe só. Bem visto."},
  {"id":"TATICA.garfo.3","texto":"Garfo limpo. O adversário só consegue salvar uma das peças."},
  {"id":"TATICA.garfo.4","texto":"Um ataque duplo bonito: agora ele perde alguma coisa."},
  {"id":"TATICA.material.1","texto":"Você ganhou material nesse lance. Confira se tudo segue protegido."},
  {"id":"ALERTA.mate1.1","texto":"Cuidado: eu tenho xeque-mate no próximo lance se você deixar."},
  {"id":"ALERTA.captura.1","texto":"Atenção: tenho uma captura forte no ar. Veja o que está sem defesa."},
  {"id":"ERRO.captura.1","texto":"Esse lance deixa uma peça sua ser capturada de graça. Veja as defesas."},
  {"id":"ERRO.geral.1","texto":"Esse lance piora a sua posição. Olhe o que mudou antes de seguir."},
  {"id":"ROQUE.eu.1","texto":"Bom [[roque]]: o rei sai do centro e a torre entra no jogo."},
  {"id":"ROQUE.ele.1","texto":"Eu fiz o roque: rei protegido e torre ativa para a partida."},
  {"id":"FIM.vitoria_mate.1","texto":"Xeque-mate, vitória sua. Quando quiser, a gente revê os lances."},
  {"id":"FIM.vitoria.1","texto":"Vitória sua. Depois dê uma olhada na revisão: ela mostra o que funcionou."},
  {"id":"FIM.derrota.1","texto":"Essa ficou comigo. Dá para aprender bastante: vamos rever os lances?"},
  {"id":"NOME.01","texto":"Essa é a Abertura Italiana: as brancas miram o ponto fraco do roque preto."},
  {"id":"NOME.02","texto":"Esse é o Ruy Lopez: pressão sobre o cavalo que defende o peão central."}
 ],
 "bordoes":[
  {"id":"BORDAO.acerto.1","texto":"Miau, olha só."},{"id":"BORDAO.acerto.2","texto":"Pulo certeiro."},
  {"id":"BORDAO.alerta.1","texto":"Orelha em pé."},{"id":"BORDAO.alerta.2","texto":"Bigode atento."},
  {"id":"BORDAO.calma.1","texto":"Calma, um passo de cada vez."},{"id":"BORDAO.calma.2","texto":"Sem pressa, a gente pensa."}
 ]}"""

class CatalogWriterTest {
    private fun writer(seed: Int = 1, json: String = CATALOG) = CatalogWriter(EventCatalog.parse(json), Random(seed))

    @Test fun parseReadsLinesAndFlourishes() {
        val c = EventCatalog.parse(CATALOG)
        assertEquals(4, c.variants("TATICA", "garfo").size)
        assertEquals(2, c.flourishes("acerto").size)
    }

    @Test fun parseRejectsDuplicateIdsAndMissingSection() {
        assertFailsWith<IllegalArgumentException> { EventCatalog.parse("""{"coach":"x","frases":{}}""") }
        assertFailsWith<IllegalArgumentException> {
            EventCatalog.parse("""{"eventos":[{"id":"A.b.1","texto":"x"},{"id":"A.b.1","texto":"y"}]}""")
        }
    }

    @Test fun aPraiseForAForkSpeaksTheForkFamilyAndKeepsTheCatalogId() = runTest {
        val line = writer().writeLine(fork(3), ctx)
        assertNotNull(line)
        assertTrue(line.lineId.startsWith("TATICA.garfo."), line.lineId)
        assertTrue(line.clips.last().text.isNotBlank())
    }

    @Test fun noRepeatWithinThirtyPlies() = runTest {
        val w = writer(seed = 7)
        // Quatro garfos, de 2 em 2 meios-lances: as 4 variações saem uma vez cada.
        val first = (0 until 4).map { w.writeLine(fork(3 + it * 2), ctx)!!.lineId }
        assertEquals(4, first.toSet().size, "repetiu dentro da janela: $first")
        // Fora da janela de 30 plies a variação pode voltar; dentro dela, nunca (a mais antiga volta só se não houver outra).
        val later = w.writeLine(fork(3 + 30 + 6), ctx)!!.lineId
        assertTrue(later in first)
    }

    @Test fun noRepeatOfTheForkKeyAcrossALongGame() = runTest {
        val w = writer(seed = 3)
        val seen = ArrayDeque<Pair<String, Int>>()
        for (ply in 1..120 step 8) {
            val id = w.writeLine(fork(ply), ctx)!!.lineId
            assertTrue(seen.none { (old, at) -> old == id && ply - at < 30 }, "$id repetido no ply $ply")
            seen += id to ply
        }
    }

    @Test fun balloonTextIsExactlyTheSpokenTextAndHidesSquaresAndPieces() = runTest {
        val w = writer()
        repeat(40) { n ->
            val line = w.writeLine(fork(3 + n * 2), ctx)!!
            assertEquals(line.clips.joinToString(" ") { it.text }, line.text)
            assertFalse(Regex("[a-h][1-8]").containsMatchIn(line.text), line.text)
            assertEquals("cavalo em e5", line.detail)
        }
    }

    @Test fun flourishComesFirstOneInThreeAndNeverTwiceInARow() = runTest {
        val w = writer(seed = 11)
        val lines = (0 until 90).map { w.writeLine(fork(3 + it * 2), ctx)!! }
        val with = lines.map { it.clips.size == 2 }
        assertTrue(with.zipWithNext().none { (a, b) -> a && b }, "bordão em duas seguidas")
        val share = with.count { it }.toDouble() / with.size
        assertTrue(share in 0.15..0.40, "fração de bordões $share")
        lines.filter { it.clips.size == 2 }.forEach {
            assertTrue(it.clips.first().id.startsWith("BORDAO.acerto."), it.ids.toString())
            assertTrue(it.clips.last().id.startsWith("TATICA.garfo."))
        }
    }

    @Test fun flourishMatchesTheEvent() = runTest {
        suspend fun flourishOf(spec: UtteranceSpec): String? {
            repeat(60) { n ->
                val line = writer(seed = n).writeLine(spec, ctx)
                if (line != null && line.clips.size == 2) return line.clips.first().id.substringBeforeLast('.')
            }
            return null
        }
        val threat = UtteranceSpec(Intent.ALERT_THREAT, insight(5), detail = "captura", event = CommentaryEvent.A2)
        assertEquals("BORDAO.alerta", flourishOf(threat))
        val lost = UtteranceSpec(Intent.GAME_OVER, detail = "derrota:checkmate", event = CommentaryEvent.G1)
        assertEquals("BORDAO.calma", flourishOf(lost))
        val won = UtteranceSpec(Intent.GAME_OVER, detail = "vitoria:resign", event = CommentaryEvent.G1)
        assertEquals("BORDAO.acerto", flourishOf(won))
        // Alerta de mate (A1): sem bordão, a fala vai direto.
        val mate = UtteranceSpec(Intent.ALERT_MATE, insight(5), detail = "mate1", event = CommentaryEvent.A1)
        assertNull(flourishOf(mate))
        // Acerto vem no roque (P4, spec 7.2), não no peão passado (P2).
        val castle = UtteranceSpec(Intent.CASTLE_NOTE, insight(5), detail = "tutor", event = CommentaryEvent.P4)
        assertEquals("BORDAO.acerto", flourishOf(castle))
        val passed = UtteranceSpec(Intent.PASSED_PAWN, insight(5), detail = "advance", event = CommentaryEvent.P2)
        assertNull(flourishOf(passed))
    }

    @Test fun mapsTheIntentsToTheirFamilies() = runTest {
        suspend fun id(spec: UtteranceSpec) = writer().writeLine(spec, ctx)?.lineId
        assertEquals("ALERTA.mate1.1", id(UtteranceSpec(Intent.ALERT_MATE, insight(5), detail = "mate1")))
        assertEquals("ALERTA.captura.1", id(UtteranceSpec(Intent.ALERT_THREAT, insight(5), detail = "captura")))
        assertEquals("ROQUE.eu.1", id(UtteranceSpec(Intent.CASTLE_NOTE, insight(5), detail = "player")))
        assertEquals("ROQUE.ele.1", id(UtteranceSpec(Intent.CASTLE_NOTE, insight(5), detail = "tutor")))
        assertEquals("FIM.vitoria_mate.1", id(UtteranceSpec(Intent.GAME_OVER, detail = "vitoria:checkmate")))
        assertEquals("FIM.derrota.1", id(UtteranceSpec(Intent.GAME_OVER, detail = "derrota:resign")))
        val reply = MoveExplanation.AllowsReply(MoveRef(PieceType.KNIGHT, "c3", "e4"), PieceType.PAWN, null)
        assertEquals("ERRO.captura.1", id(UtteranceSpec(Intent.EXPLAIN_WHY, insight(5), why = reply)))
        assertEquals("ERRO.geral.1", id(UtteranceSpec(Intent.WARN, insight(5))))
    }

    @Test fun openingNameMatchesTheFamilyByName() = runTest {
        val hit = ConceptHit(Concept.BOOK_OPENING, detail = "Italian Game")
        val line = writer().writeLine(UtteranceSpec(Intent.NAME_OPENING, insight(5), hit), ctx)
        assertEquals("NOME.01", line?.lineId)
    }

    @Test fun silentDetailCarriesTheReplyWhenThereIsOne() = runTest {
        val reply = MoveExplanation.AllowsReply(MoveRef(PieceType.KNIGHT, "c3", "e4"), PieceType.PAWN, null)
        val line = writer().writeLine(UtteranceSpec(Intent.EXPLAIN_WHY, insight(5), why = reply), ctx)!!
        assertEquals("cavalo c3→e4", line.detail)
        assertFalse(Regex("[a-h][1-8]").containsMatchIn(line.text))
    }

    @Test fun unmappedIntentsAndMissingKeysReturnNull() = runTest {
        assertNull(writer().writeLine(UtteranceSpec(Intent.START), ctx))
        assertNull(writer().writeLine(UtteranceSpec(Intent.REVIEW_RESULT), ctx))
        // SEESAW sem a família no catálogo.
        assertNull(writer().writeLine(UtteranceSpec(Intent.SEESAW, insight(5)), ctx))
    }

    // ---- integração com BankLoadingWriter ----

    private val bank = PhraseBank.parse("""{"coach":"sarah","frases":{"START":{"_":["Vamos jogar, com o banco antigo."]}}}""")

    @Test fun bankLoadingWriterPrefersTheCatalogAndFallsBackToTheBank() = runTest {
        val w = BankLoadingWriter(Random(1), loadCatalog = { EventCatalog.parse(CATALOG) }) { bank }
        val said = w.writeLine(fork(3), ctx)
        assertTrue(said?.lineId?.startsWith("TATICA.garfo.") == true)
        // Intenção fora do catálogo: o banco antigo fala, e não há VoiceLine.
        assertNull(w.writeLine(UtteranceSpec(Intent.START), ctx))
        assertEquals("Vamos jogar, com o banco antigo.", w.write(UtteranceSpec(Intent.START), ctx))
    }

    @Test fun bankLoadingWriterWithoutCatalogBehavesAsBefore() = runTest {
        val w = BankLoadingWriter(Random(1), loadCatalog = { null }) { bank }
        assertNull(w.writeLine(fork(3), ctx))
        assertNotNull(w.write(fork(3), ctx))
    }

    @Test fun bankLoadingWriterSurvivesCatalogErrors() = runTest {
        val w = BankLoadingWriter(Random(1), warn = {}, loadCatalog = { error("sem recurso") }) { bank }
        assertEquals("Vamos jogar, com o banco antigo.", w.write(UtteranceSpec(Intent.START), ctx))
    }

    @Test fun spokenTextOfWriteIsTheBalloonText() = runTest {
        val w = BankLoadingWriter(Random(5), loadCatalog = { EventCatalog.parse(CATALOG) }) { bank }
        val line = w.writeLine(fork(3), ctx)!!
        assertNotEquals("", line.text)
        val w2 = BankLoadingWriter(Random(5), loadCatalog = { EventCatalog.parse(CATALOG) }) { bank }
        assertEquals(line.text, w2.write(fork(3), ctx))
    }

    // --- Mutações que o QA do #615 achou vivas: M6 (bordão fora da janela), M2 (fronteira) e M13 (fallback). ---

    private val twoForks = """{"eventos":[{"id":"TATICA.garfo.1","texto":"Garfo um."},{"id":"TATICA.garfo.2","texto":"Garfo dois."}],"bordoes":[]}"""
    private suspend fun idAt(w: CatalogWriter, ply: Int) = w.writeLine(fork(ply, event = null), ctx)!!.lineId

    /** M6: o bordão também conta na janela; com outro fresco, o mesmo não volta em 30 plies. */
    @Test fun aFlourishDoesNotRepeatWithinThirtyPlies() = runTest {
        for (seed in 0 until 25) {
            // flourishOneIn = 1: todo bordão possível sai (nunca dois seguidos), então ele vem nos plies 1, 5, 9...
            val w = CatalogWriter(EventCatalog.parse(CATALOG), Random(seed), flourishOneIn = 1)
            val first = w.writeLine(fork(1), ctx)!!
            val none = w.writeLine(fork(3), ctx)!!
            val second = w.writeLine(fork(5), ctx)!!
            assertEquals(2, first.clips.size, "seed $seed")
            assertEquals(1, none.clips.size, "seed $seed")
            assertEquals(2, second.clips.size, "seed $seed")
            assertNotEquals(first.ids.first(), second.ids.first(), "bordão repetido em 4 plies (seed $seed)")
        }
    }

    /** M13: sem variação fresca, volta a dita há mais tempo (e não a mais recente). */
    @Test fun whenEverythingWasSaidInTheWindowTheOldestComesBack() = runTest {
        for (seed in 0 until 10) {
            val w = writer(seed, twoForks)
            val a = idAt(w, 1)
            val b = idAt(w, 3)
            assertNotEquals(a, b, "seed $seed")
            assertEquals(a, idAt(w, 5), "a mais antiga é $a (seed $seed)")
            assertEquals(b, idAt(w, 7), "agora a mais antiga é $b (seed $seed)")
            assertEquals(a, idAt(w, 9), "seed $seed")
        }
    }

    /** M2: com exatamente 30 plies a variação já está fresca; com 29 ainda não. */
    @Test fun theThirtyPlyBoundaryIsInclusive() = runTest {
        val at29 = mutableSetOf<String>()
        val at30 = mutableSetOf<String>()
        for (seed in 0 until 40) {
            val first = idAt(writer(seed, twoForks), 1)
            val w29 = writer(seed, twoForks).also { idAt(it, 1) }
            val w30 = writer(seed, twoForks).also { idAt(it, 1) }
            if (idAt(w29, 30) == first) at29 += "seed$seed"
            if (idAt(w30, 31) == first) at30 += "seed$seed"
        }
        assertTrue(at29.isEmpty(), "com 29 plies ainda não pode repetir: $at29")
        assertTrue(at30.isNotEmpty(), "com 30 plies a primeira já pode voltar")
    }
}

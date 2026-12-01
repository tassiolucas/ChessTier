package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPersona
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.CatalogWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/**
 * AC-VOZ-07 (docs/aceite/voz.md): "Fala sem áudio pronto é omitida, ou trocada por uma variante gravada; nunca vai para o TTS."
 * Lote 5 (#759): o nome falado das aberturas sem `NOME.NN` longo. Sem áudio no pacote (`pronto: false`) a Sarah segue com a frase pronta
 * `ABERTURA.livro`; com áudio (`pronto: true`) fala "Essa é a Defesa Caro-Kann.".
 */
class OpeningShortNameTest {
    private val tutor = CoachPersona("sarah", "Sarah", feminine = true, voice = CoachVoice())
    private val ctx = WriterContext("Tássio", tutor)

    private fun catalog(ready: Boolean, extra: String = "") = """{"coach":"sarah","frases":{},
 "eventos":[
  {"id":"ABERTURA.livro.1","texto":"Essa é uma abertura conhecida. Vou deixar o nome no texto."},
  {"id":"NOME.01","texto":"Essa é a Abertura Italiana: as brancas miram o ponto fraco do roque preto."}
 ],
 "nomes":[
  {"id":"NOME.040","familia":"Defesa Caro-Kann","texto":"Essa é a Defesa Caro-Kann.","tag":"thoughtful","pronto":$ready},
  {"id":"NOME.041","familia":"Gambito Letão","texto":"Esse é o Gambito Letão.","tag":"thoughtful","pronto":false}$extra
 ]}"""

    private fun insight() = MoveInsight(
        ply = 5, mover = Side.WHITE, isPlayer = true, piece = PieceType.KNIGHT, from = "g5", to = "f7", san = "Nf7",
        quality = MoveQuality.GOOD, concepts = emptyList(), missed = emptyList(), refutation = null, phase = CoachPhase.OPENING,
    )

    private suspend fun said(json: String, opening: String) =
        CatalogWriter(EventCatalog.parse(json), Random(1)).writeLine(UtteranceSpec(Intent.NAME_OPENING, insight(), ConceptHit(Concept.BOOK_OPENING, detail = opening)), ctx)

    @Test fun speaksTheShortNameWhenItsAudioIsReady() = runTest {
        val line = said(catalog(ready = true), "Caro-Kann Defense")!!
        assertEquals("NOME.040", line.lineId)
        assertEquals("Essa é a Defesa Caro-Kann.", line.text)
    }

    @Test fun fallsBackToTheReadyPhraseWhileTheAudioDoesNotExist() = runTest {
        val line = said(catalog(ready = false), "Caro-Kann Defense")!!
        assertEquals("ABERTURA.livro.1", line.lineId)
        assertEquals("Caro-Kann Defense", line.detail) // o nome continua à vista, no texto menor
    }

    @Test fun anEntryNotMarkedReadyNeverSpeaks() = runTest {
        assertEquals("ABERTURA.livro.1", said(catalog(ready = true), "Latvian Gambit")!!.lineId)
        assertNull(EventCatalog.parse(catalog(ready = true)).shortName("Gambito Letão"))
    }

    @Test fun theLongNameClipStillWinsOverTheShortOne() = runTest {
        assertEquals("NOME.01", said(catalog(ready = true), "Italian Game")!!.lineId)
    }

    @Test fun aRepeatedIdInTheNamesSectionIsRejected() {
        val dup = """,{"id":"NOME.040","familia":"Defesa Rat","texto":"Essa é a Defesa Rat.","pronto":true}"""
        assertFailsWith<IllegalArgumentException> { EventCatalog.parse(catalog(ready = true, extra = dup)) }
    }
}

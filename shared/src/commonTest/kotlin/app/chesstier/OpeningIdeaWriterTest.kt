package app.chesstier

import app.chesstier.analysis.OpeningIdeas
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.OpeningIdeaWriter
import app.chesstier.coach.CoachPhase
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.analysis.MoveQuality
import app.chesstier.insight.PieceType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpeningIdeaWriterTest {
    private val json = """{"families":[
        {"family":"Italian Game","white":"Brancas: bispo em c4 mirando f7.","black":"Pretas: defender f7 com calma.","breaks":"Ruptura d4.","mistakes":"Erro comum."},
        {"family":"Sicilian Defense","white":"Brancas: atacar no centro com d4.","black":"Pretas: jogo no flanco da dama.","breaks":"Ruptura d5.","mistakes":"Erro."}]}"""
    private val ideas = OpeningIdeas.parse(json)
    private val base = CoachWriter { spec, _ -> "Isso é a ${spec.focus?.detail}." }
    private val ctx = WriterContext(playerName = "", coach = CoachPersonas.Phael)

    private fun opening(name: String?, playerIsWhite: Boolean = true): UtteranceSpec {
        val mover = if (playerIsWhite) Side.WHITE else Side.BLACK
        val insight = MoveInsight(
            ply = 5, mover = mover, isPlayer = true, piece = PieceType.BISHOP, from = "f1", to = "c4", san = "Bc4",
            quality = MoveQuality.GOOD, concepts = emptyList(), missed = emptyList(), refutation = null, phase = CoachPhase.OPENING,
        )
        return UtteranceSpec(Intent.NAME_OPENING, insight, ConceptHit(Concept.BOOK_OPENING, detail = name))
    }

    private fun writer(loaded: OpeningIdeas? = ideas) = OpeningIdeaWriter(base) { loaded }

    @Test
    fun knownFamilyGetsTheOwnSidePlanAfterTheName() = runTest {
        val text = writer().write(opening("Abertura Italiana"), ctx)
        assertEquals("Isso é a Abertura Italiana. Brancas: bispo em c4 mirando f7.", text)
    }

    @Test
    fun embeddedBookNameWithoutHeadWordStillMatchesTheFamily() = runTest {
        // Enquanto o livro completo carrega, o nome vem do livro embutido: "Italiana", "Siciliana".
        assertEquals("Isso é a Italiana. Brancas: bispo em c4 mirando f7.", writer().write(opening("Italiana"), ctx))
        assertTrue(writer().write(opening("Siciliana", playerIsWhite = false), ctx)!!.endsWith("Pretas: jogo no flanco da dama."))
    }

    @Test
    fun headWordNameOnlyMatchesTheFamilyWithTheSameHead() = runTest {
        val w = OpeningIdeaWriter(base) {
            OpeningIdeas.parse(
                """{"families":[
                {"family":"English Opening","white":"Brancas: c4 e flanco.","black":"Pretas: responder no centro.","breaks":"b","mistakes":"m"},
                {"family":"Zukertort Opening","white":"Brancas: Cf3 flexível.","black":"Pretas: centro.","breaks":"b","mistakes":"m"}]}""",
            )
        }
        // "Defesa" não é "Abertura": não casa, e não gasta a vez da família.
        assertEquals("Isso é a Defesa Inglesa.", w.write(opening("Defesa Inglesa"), ctx))
        assertEquals("Isso é a Defesa Zukertort.", w.write(opening("Defesa Zukertort"), ctx))
        // Com a cabeça certa, ou sem cabeça, casa (e a vez ainda estava livre).
        assertTrue(w.write(opening("Inglesa"), ctx)!!.contains("c4 e flanco"))
        assertTrue(w.write(opening("Zukertort"), ctx)!!.contains("Cf3 flexível"))
    }

    @Test
    fun variationOfAKnownFamilyAlsoMatchesAndBlackPlayerGetsTheBlackPlan() = runTest {
        val text = writer().write(opening("Defesa Siciliana, Variante Najdorf", playerIsWhite = false), ctx)
        assertTrue(text!!.endsWith("Pretas: jogo no flanco da dama."), text)
    }

    @Test
    fun theIdeaIsToldOnlyOncePerFamilyPerGame() = runTest {
        val w = writer()
        w.write(opening("Defesa Siciliana"), ctx)
        assertEquals("Isso é a Defesa Siciliana, Variante Najdorf.", w.write(opening("Defesa Siciliana, Variante Najdorf"), ctx))
        assertTrue(w.write(opening("Abertura Italiana"), ctx)!!.contains("bispo em c4"))
    }

    @Test
    fun aNewGameTellsTheIdeaAgain() = runTest {
        val w = writer()
        w.write(opening("Abertura Italiana"), ctx)
        w.write(UtteranceSpec(Intent.START), ctx)
        assertTrue(w.write(opening("Abertura Italiana"), ctx)!!.contains("bispo em c4"))
    }

    @Test
    fun unknownFamilyOrIdeasNotLoadedYetKeepTheBaseLineUntouched() = runTest {
        assertEquals("Isso é a Defesa Qualquer.", writer().write(opening("Defesa Qualquer"), ctx))
        val before = writer(null).write(opening("Abertura Italiana"), ctx)
        assertEquals("Isso é a Abertura Italiana.", before)
        assertFalse(before!!.contains("Brancas"))
    }

    @Test
    fun ideaNotToldWhileTheIdeasWereNotLoadedCanStillBeToldLater() = runTest {
        var loaded: OpeningIdeas? = null
        val w = OpeningIdeaWriter(base) { loaded }
        w.write(opening("Abertura Italiana"), ctx)
        loaded = ideas
        assertTrue(w.write(opening("Abertura Italiana"), ctx)!!.contains("bispo em c4"))
    }

    @Test
    fun otherIntentsPassThrough() = runTest {
        val spec = UtteranceSpec(Intent.PRAISE)
        assertEquals(base.write(spec, ctx), writer().write(spec, ctx))
    }
}

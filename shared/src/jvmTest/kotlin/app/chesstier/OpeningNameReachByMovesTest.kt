package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.AnalysisQueue
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningEntry
import app.chesstier.analysis.OpeningIndex
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.writer.CatalogKeys
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.insight.InsightBuilder
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-VOZ-07 (docs/aceite/voz.md) e lote 5 (#759), QA do #766 (qabox-3, Vienense): o teste por NOME ([OpeningNameReachTest]) só prova nome→clipe.
 * Este prova o ALCANCE por lances: para CADA fala `NOME.*` (as longas e as 98 curtas) existe uma sequência de lances do livro que, jogada pelo
 * caminho real do app (análise, detectores, `CommentaryDirector`, `CatalogKeys.openingName`), faz a Sarah anunciar a abertura com aquele clipe.
 * Sem isso o clipe é crédito gasto à toa.
 */
class OpeningNameReachByMovesTest {
    private val root = File("../composeApp/src/commonMain/composeResources/files")
    private val bank = EventCatalog.parse(File(root, "coach/sarah/pt-BR.json").readText().replace("\"pronto\": false", "\"pronto\": true"))
    private val catalog = OpeningCatalog.parse(File(root, "openings/openings.tsv").readText())

    @BeforeTest
    fun installTheFullBook() = OpeningBook.install(OpeningIndex(catalog))

    @AfterTest
    fun uninstallTheFullBook() = OpeningBook.uninstall()

    /** Motor sem opinião: posição igual, sem lance sugerido. O anúncio da abertura não depende da avaliação. */
    private object FlatEngine : AnalysisEngine {
        override val name = "plano"
        override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long) = PositionAnalysis(fen, listOf(Line(Eval(cp = 0), emptyList())), depth = 0)
    }

    /** Joga [moves] com o jogador de [white]; devolve o que a Sarah anuncia (ply e clipe `NOME.*`) como nome da abertura. */
    private suspend fun announcements(moves: List<String>, playerWhite: Boolean): List<Pair<Int, String>> {
        val queue = AnalysisQueue(FlatEngine)
        val director = CommentaryDirector(CoachPersonas.Sarah.voice, random = Random(1)).also { it.opinions = CoachPersonas.Sarah.opinionBank }
        val me = if (playerWhite) Side.WHITE else Side.BLACK
        val out = mutableListOf<Pair<Int, String>>()
        val history = mutableListOf<Double>()
        for (ply in 1..moves.size) {
            val analysis = queue.analyseLastMove(moves.take(ply)) ?: break
            val isPlayer = analysis.mover == me
            val insight = InsightBuilder.build(analysis, isPlayer, moves.take(ply), history.toList(), null)
            history += if (isPlayer) analysis.winPctAfter else 100.0 - analysis.winPctAfter
            val spec = director.onMove(insight) ?: continue
            if (spec.intent != Intent.NAME_OPENING || spec.event != CommentaryEvent.P6) continue
            CatalogKeys.openingName(spec, bank)?.let { out += ply to it.id }
        }
        return out
    }

    private fun candidatesFor(clipId: String, index: OpeningIndex): List<OpeningEntry> = catalog.entries
        .filter { e ->
            val name = index.mostSpecificName(e.movesUci)?.takeUnless { it.isGeneric }?.name ?: return@filter false
            val spec = app.chesstier.coach.director.UtteranceSpec(
                Intent.NAME_OPENING, focus = app.chesstier.insight.ConceptHit(app.chesstier.insight.Concept.BOOK_OPENING, detail = name),
            )
            CatalogKeys.openingName(spec, bank)?.id == clipId
        }
        .sortedBy { it.movesUci.size }

    @Test
    fun everyNameClipIsAnnouncedByPlayingSomeBookLine() = runBlocking {
        val index = OpeningIndex(catalog)
        val unreached = mutableListOf<String>()
        for (clip in bank.family("NOME").map { it.id }.sorted()) {
            val reached = candidatesFor(clip, index).take(MAX_TRIES).any { e ->
                listOf(true, false).any { white -> announcements(e.movesUci, white).any { it.second == clip } }
            }
            if (!reached) unreached += clip
        }
        assertTrue(unreached.isEmpty(), "falas NOME que nenhuma sequência de lances do livro faz a Sarah anunciar (gaste crédito só no que toca): $unreached")
    }

    /** O caso do QA: 1.e4 e5 2.Nc3 (Vienense) tem de anunciar NOME.27, com o jogador de brancas, sem esperar 3.Nf3 ("A teoria acabou"). */
    @Test
    fun viennaIsAnnouncedAfterTheTwoMovesOfTheFamily() = runBlocking {
        val said = announcements("e2e4 e7e5 b1c3".split(' '), playerWhite = true)
        assertTrue(said.any { it.second == "NOME.27" }, "Vienense não anunciada por 1.e4 e5 2.Nc3: $said")
    }

    /**
     * QA #766, segunda reprovação (AC-VOZ-07): 1.d4 d5 2.Bf4 é "Queen's Pawn Game: Accelerated London System" no livro completo; a Sarah dizia
     * NOME.38 (Abertura do Peão da Dama, a família genérica do rótulo) e o texto menor "Sistema Acelerado de Londres". Tem de dizer NOME.37.
     */
    @Test
    fun londonIsAnnouncedAsTheLondonSystemNotAsTheQueensPawnFamily() = runBlocking {
        val said = announcements("d2d4 d7d5 c1f4".split(' '), playerWhite = true)
        assertTrue(said.any { it.second == "NOME.37" }, "Londres não anunciada por 1.d4 d5 2.Bf4: $said")
        assertTrue(said.none { it.second == "NOME.38" }, "Londres anunciada como Abertura do Peão da Dama: $said")
    }

    /** A causa no aparelho: com o livro embutido (carga do completo ainda não terminou) a Vienense não é teoria nem tem nome. */
    @Test
    fun withOnlyTheEmbeddedBookViennaIsNotAnnouncedWhichIsWhyScriptedMovesWaitForTheFullBook() = runBlocking {
        OpeningBook.uninstall()
        val said = announcements("e2e4 e7e5 b1c3".split(' '), playerWhite = true)
        assertTrue(said.none { it.second == "NOME.27" }, "o livro embutido passou a conhecer a Vienense; o espera em playScriptedMoves pode sair: $said")
    }

    private companion object { const val MAX_TRIES = 40 }
}

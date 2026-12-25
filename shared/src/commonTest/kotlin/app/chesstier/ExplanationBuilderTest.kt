package app.chesstier

import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.explain.ExplanationBuilder
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.explain.MoveRef
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.TemplateWriter
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.PieceType
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Posições clássicas: o jogador (quem joga [uci]) erra e [reply] é a melhor resposta do adversário. */
private fun analysis(
    fenBefore: String,
    uci: String,
    reply: String?,
    quality: MoveQuality = MoveQuality.BLUNDER,
    best: String? = null,
): MoveAnalysis {
    val before = ChessGame.fromFen(fenBefore)
    val after = before.copy().also { it.applyMove(Move.fromUci(uci)!!) }
    val lines = reply?.let { listOf(Line(Eval(cp = 300), listOf(it))) }.orEmpty()
    return MoveAnalysis(
        ply = 6, fenBefore = fenBefore, fenAfter = after.fen(), uci = uci, san = before.san(Move.fromUci(uci)!!),
        mover = Side.ofSideToMove(before.sideToMove),
        before = PositionAnalysis(fenBefore, emptyList(), 10), after = PositionAnalysis(after.fen(), lines, 10),
        winPctBefore = 50.0, winPctAfter = 10.0, quality = quality, bestUci = best, bestSan = null,
    )
}

private const val PASTOR = "r1bqkbnr/pppp1ppp/2n5/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR b KQkq - 3 3"
private const val PECA_SOLTA = "4k3/8/8/4p3/8/8/8/1B2K3 b - - 0 1"
private const val GARFO = "r3k3/8/8/1N6/8/8/8/4K3 b - - 0 1"
private const val ABERTURA = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"

class ExplanationBuilderTest {
    @Test
    fun matedoPastorCitaOMate() {
        val why = ExplanationBuilder.build(analysis(PASTOR, "g8f6", "h5f7")).first()
        assertIs<MoveExplanation.AllowsReply>(why)
        assertEquals("REPLY_CHECKMATE", why.key)
        assertEquals(MoveRef(PieceType.QUEEN, "h5", "f7"), why.reply)
    }

    @Test
    fun pecaSoltaCitaQuemCaptura() {
        val why = ExplanationBuilder.build(analysis(PECA_SOLTA, "e5e4", "b1e4")).first()
        assertIs<MoveExplanation.AllowsReply>(why)
        assertEquals("REPLY_CAPTURE", why.key)
        assertEquals(MoveRef(PieceType.BISHOP, "b1", "e4"), why.reply)
        assertEquals(PieceType.PAWN, why.captured)
    }

    @Test
    fun garfoDeCavaloCitaAResposta() {
        val why = ExplanationBuilder.build(analysis(GARFO, "a8a6", "b5c7")).first()
        assertIs<MoveExplanation.AllowsReply>(why)
        assertEquals("REPLY_FORK", why.key)
        assertEquals(MoveRef(PieceType.KNIGHT, "b5", "c7"), why.reply)
    }

    @Test
    fun erroPosicionalComparaComOMelhor() {
        val list = ExplanationBuilder.build(analysis(ABERTURA, "h7h6", null, MoveQuality.MISTAKE, best = "b8c6"))
        val why = list.single()
        assertIs<MoveExplanation.BetterWas>(why)
        assertEquals(MoveRef(PieceType.KNIGHT, "b8", "c6"), why.best)
        assertTrue(why.reason in setOf(Concept.DEVELOPS_MINOR, Concept.CONTROLS_CENTER), "razão: ${why.reason}")
    }

    @Test
    fun trocaIgualNaoEPunicao() {
        // Dxe5 dxe5: recaptura de troca igual, sem ganho.
        val fen = "4k3/8/3p4/4p3/3P4/8/8/4K3 b - - 0 1"
        assertTrue(ExplanationBuilder.build(analysis(fen, "e8d7", "d4e5")).isEmpty())
    }

    @Test
    fun melhorQueFazOMesmoQueOJogadoNaoEExplicacao() {
        // Cf6 e Cc6 desenvolvem: "desenvolvia" não distingue um do outro.
        val list = ExplanationBuilder.build(analysis(ABERTURA, "g8f6", null, MoveQuality.MISTAKE, best = "b8c6"))
        assertTrue(list.none { it is MoveExplanation.BetterWas && it.reason == Concept.DEVELOPS_MINOR }, "$list")
    }

    @Test
    fun taticaVemAntesDaComparacao() {
        val list = ExplanationBuilder.build(analysis(PECA_SOLTA, "e5e4", "b1e4", best = "e8d7"))
        assertEquals("REPLY_CAPTURE", list.first().key)
    }

    @Test
    fun lanceBomNaoTemExplicacao() {
        // Lance bom não tem razão de erro (resposta que pune, melhor lance); só razões positivas (#83).
        assertTrue(ExplanationBuilder.build(analysis(PASTOR, "g8f6", "h5f7", MoveQuality.GOOD)).all { it is MoveExplanation.Positive })
    }

    @Test
    fun insightDaAnaliseCarregaAsRazoes() {
        val insight = InsightBuilder.build(analysis(PASTOR, "g8f6", "h5f7"), isPlayer = true)
        assertEquals("REPLY_CHECKMATE", insight.explanations.first().key)
        assertNull(InsightBuilder.build(PASTOR, "g8f6").explanations.firstOrNull())
    }
}

class ExplanationSpeechTest {
    private val bank = PhraseBank.parse(
        """{"coach":"sarah","versao":1,"frases":{"EXPLAIN_WHY":{
            "REPLY_CAPTURE":["Isso deixa {reply} pegar {target} em {target_casa}."],
            "REPLY_CHECKMATE":["Agora {reply} vai a {reply_casa} e é xeque-mate."],
            "BETTER":["O melhor era {best} em {best_casa}, porque {reason}."],
            "_":["Esse lance dá ao adversário uma resposta forte."]}}}""",
    )

    private val ctx = WriterContext("", CoachPersonas.Sarah)

    private suspend fun fala(spec: UtteranceSpec) = TemplateWriter(bank, Random(1)).writeOrNull(spec, ctx)

    @Test
    fun capturaViraFrasaComPecaECasa() = runTest {
        val insight = InsightBuilder.build(analysis(PECA_SOLTA, "e5e4", "b1e4"), isPlayer = true)
        val spec = UtteranceSpec(Intent.EXPLAIN_WHY, insight, why = insight.explanations.first())
        assertEquals("Isso deixa meu bispo pegar seu peão em e4.", fala(spec))
    }

    @Test
    fun mateViraFraseSemNotacao() = runTest {
        val insight = InsightBuilder.build(analysis(PASTOR, "g8f6", "h5f7"), isPlayer = true)
        val spec = UtteranceSpec(Intent.EXPLAIN_WHY, insight, why = insight.explanations.first())
        assertEquals("Agora minha dama vai a f7 e é xeque-mate.", fala(spec))
    }

    @Test
    fun comparacaoDizOQueOMelhorFazia() = runTest {
        val insight = InsightBuilder.build(analysis(ABERTURA, "h7h6", null, MoveQuality.MISTAKE, best = "g8f6"), isPlayer = true)
        val why = insight.explanations.first()
        val text = fala(UtteranceSpec(Intent.EXPLAIN_WHY, insight, why = why))!!
        assertTrue(text.startsWith("O melhor era o cavalo em f6, porque "), text)
    }

    @Test
    fun semRazaoCaiNaFraseGeral() = runTest {
        val writer = TemplateWriter(bank, Random(1))
        assertEquals("Esse lance dá ao adversário uma resposta forte.", writer.writeOrNull(UtteranceSpec(Intent.EXPLAIN_WHY), ctx))
        assertEquals("EXPLAIN_WHY/_", writer.lastKey)
    }
}

class DirectorExplanationTest {
    private fun director() = CommentaryDirector(CoachVoice(), random = Random(3))

    @Test
    fun erroComRefutacaoTaticaFalaOPorque() {
        val insight = InsightBuilder.build(analysis(PECA_SOLTA, "e5e4", "b1e4"), isPlayer = true, movesUci = null)
        val spec = director().onMove(insight.copy(refutation = null))!!
        assertEquals(Intent.EXPLAIN_WHY, spec.intent)
        assertEquals("REPLY_CAPTURE", spec.why?.key)
    }

    @Test
    fun erroPosicionalFalaOMelhorLance() {
        val insight = InsightBuilder.build(analysis(ABERTURA, "h7h6", null, MoveQuality.MISTAKE, best = "g8f6"), isPlayer = true)
        val spec = director().onMove(insight)!!
        assertEquals(Intent.EXPLAIN_WHY, spec.intent)
        assertEquals("BETTER", spec.why?.key)
    }

    @Test
    fun blunderComMomentoDeEnsinoContinuaTeachComAPorque() {
        val insight = InsightBuilder.build(analysis(PECA_SOLTA, "e5e4", "b1e4"), isPlayer = true)
        val spec = director().onMove(insight)!!
        // O erro tem refutação e o cooldown de ensino está livre: o momento de ensino vence, mas carrega a razão.
        assertEquals(Intent.TEACH, spec.intent)
        assertEquals("REPLY_CAPTURE", spec.why?.key)
    }
}

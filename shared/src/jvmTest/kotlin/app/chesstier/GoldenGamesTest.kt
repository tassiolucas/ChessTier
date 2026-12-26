package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.AnalysisQueue
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPersona
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.threat.ThreatFinder
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * Testes de ouro (#575): as 3 partidas do Anexo C da spec #561 passam pelo pipeline do app (classificador, detectores,
 * `PositionRead`, `ThreatFinder`, `CommentaryDirector`) com as análises gravadas do Stockfish (`golden/games.json`),
 * sem motor. O jogador é o lado que não é o bot.
 */
internal class RecordedEngine(private val positions: Map<String, List<Line>>) : AnalysisEngine {
    override val name = "gravado"
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        val key = fen.split(' ').take(4).joinToString(" ")
        val lines = positions[key] ?: error("posição sem análise gravada: $key")
        return PositionAnalysis(fen, lines.take(multiPv), depth = 0)
    }
}

internal class GoldenGame(val id: String, val playerWhite: Boolean, val moves: List<String>)

/** Uma fala do diretor num meio-lance, com a chance do jogador depois dele. */
internal data class Spoken(val ply: Int, val spec: UtteranceSpec, val winPct: Double, val swing: Double)

internal class GoldenReplay(val game: GoldenGame, val spoken: List<Spoken>) {
    val plies get() = game.moves.size
    fun at(ply: Int): Spoken? = spoken.firstOrNull { it.ply == ply }
    fun events(): List<Pair<Int, CommentaryEvent?>> = spoken.map { it.ply to it.spec.event }
}

internal object Golden {
    private val root: JsonObject by lazy {
        val text = Golden::class.java.getResourceAsStream("/golden/games.json")!!.readBytes().decodeToString()
        Json.parseToJsonElement(text).jsonObject
    }

    val games: List<GoldenGame> by lazy {
        root.getValue("games").jsonArray.map {
            val o = it.jsonObject
            GoldenGame(o.getValue("id").jsonPrimitive.content, o.getValue("playerWhite").jsonPrimitive.boolean, o.getValue("moves").jsonPrimitive.content.split(' '))
        }
    }

    fun game(id: String) = games.first { it.id == id }

    private val positions: Map<String, List<Line>> by lazy {
        root.getValue("positions").jsonObject.mapValues { (_, lines) ->
            (lines as JsonArray).map { l ->
                val o = l.jsonObject
                Line(Eval(cp = o.getValue("c").jsonPrimitive.intOrNull, mate = o.getValue("m").jsonPrimitive.intOrNull), o.getValue("pv").jsonPrimitive.content.split(' '))
            }
        }
    }

    /** O motor que devolve as análises gravadas (laboratório #585: partidas de ouro sem Stockfish). */
    fun recordedEngine(): AnalysisEngine = RecordedEngine(positions)

    /** Reproduz o que o `TrainingFacade` faz a cada lance (análise, histórico, ameaça, insight, diretor), sem o motor. */
    suspend fun replay(id: String, persona: CoachPersona = CoachPersonas.Sarah): GoldenReplay {
        val game = game(id)
        return GoldenReplay(game, replayMoves(game, RecordedEngine(positions), persona))
    }
}

/**
 * O pipeline do app a cada lance (análise, histórico, ameaça, insight, diretor) sobre [game] com o [engine] dado
 * (gravado nos testes de ouro, Stockfish no laboratório #585). Quem fala é o [persona]; o jogador é o lado de `playerWhite`.
 */
internal suspend fun replayMoves(game: GoldenGame, engine: AnalysisEngine, persona: CoachPersona): List<Spoken> {
    val queue = AnalysisQueue(engine)
    val threats = ThreatFinder(engine)
    val director = CommentaryDirector(persona.voice, random = Random(1)).also { it.opinions = persona.opinionBank }
    val me = if (game.playerWhite) Side.WHITE else Side.BLACK
    val history = mutableListOf<Double>()
    val spoken = mutableListOf<Spoken>()
    for (ply in 1..game.moves.size) {
        val analysis = queue.analyseLastMove(game.moves.take(ply)) ?: error("sem análise do lance $ply de ${game.id}")
        val isPlayer = analysis.mover == me
        val mine = if (isPlayer) analysis.winPctAfter else 100.0 - analysis.winPctAfter
        val threat = if (!isPlayer) threats.threatAfter(analysis.fenAfter) else null
        val insight = InsightBuilder.build(analysis, isPlayer, game.moves.take(ply), history.toList(), threat)
        history += mine
        director.onMove(insight)?.let { spoken += Spoken(ply, it, mine, insight.read?.swing ?: 0.0) }
    }
    return spoken
}

/** As metas da seção 3.6 da spec, medidas no nível do diretor (o texto final vem do catálogo, I4/I5). */
internal class Section36(val replays: List<GoldenReplay>) {
    private val generic = setOf(Intent.OPPONENT_INTENT, Intent.OPPONENT_SLIP)
    val plies = replays.sumOf { it.plies }
    val spoken = replays.flatMap { r -> r.spoken.map { r.game.id to it } }

    /** Falas por meio-lance (meta 20% a 30%). */
    val rate: Double get() = spoken.size.toDouble() / plies

    /** Elogio sem conceito e outras falas de relógio (meta 0). F6 é evento da spec e fica de fora. A opinião (#241, AC-TUT-02) é pedido do Dono e fica de fora. */
    val genericCount get() = spoken.count { (_, s) -> s.spec.intent in generic || (s.spec.intent == Intent.PRAISE && s.spec.focus == null) }

    /** Elogio com o jogador ≤ 15% e sem melhora de pelo menos 6 pontos (meta 0). */
    val praiseWhenLost get() = spoken.count { (_, s) ->
        s.spec.intent == Intent.PRAISE && s.winPct <= 15.0 && s.swing < 6.0
    }

    /** A mesma fala (intenção, conceito, detalhe) de novo em até 30 meios-lances na mesma partida (meta 0; a variação do texto é do catálogo). */
    val repeatedWithin30 get() = replays.sumOf { r ->
        r.spoken.withIndex().count { (k, s) ->
            r.spoken.take(k).any { o -> s.ply - o.ply <= 30 && o.spec.intent == s.spec.intent && o.spec.focus?.concept == s.spec.focus?.concept && o.spec.detail == s.spec.detail }
        }
    }

    /** Falas de evento com motivo, plano, ameaça ou regra explícitos (o resto é estado e fase, que o catálogo fecha com a regra de conduta). */
    val withExplicitReason get() = spoken.count { (_, s) -> s.spec.event in REASON_EVENTS || s.spec.event == null }

    fun summary(): String = buildString {
        for (r in replays) appendLine("${r.game.id}: ${r.spoken.size} falas em ${r.plies} meios-lances (${"%.0f".format(r.spoken.size * 100.0 / r.plies)}%)")
        appendLine("total: ${spoken.size} falas em $plies meios-lances (${"%.1f".format(rate * 100)}%)")
        appendLine("genéricas: $genericCount · elogio com jogador ≤15% sem melhora: $praiseWhenLost")
        appendLine("mesma fala em ≤30 plies: $repeatedWithin30 · eventos com razão explícita: ${withExplicitReason * 100 / spoken.size}%")
    }

    companion object {
        val REASON_EVENTS = setOf(
            CommentaryEvent.A1, CommentaryEvent.A2, CommentaryEvent.E1, CommentaryEvent.E2, CommentaryEvent.T1, CommentaryEvent.T2,
            CommentaryEvent.T3, CommentaryEvent.T4, CommentaryEvent.P1, CommentaryEvent.P2, CommentaryEvent.P5, CommentaryEvent.F5,
        )
    }
}

class GoldenGamesTest {
    /** O app instala o livro completo (3,4 mil aberturas) na partida; sem ele só valem as 17 linhas do livro mínimo. */
    @BeforeTest
    fun installTheFullBook() {
        OpeningBook.install(OpeningIndex(OpeningCatalog.parse(File("../composeApp/src/commonMain/composeResources/files/openings/openings.tsv").readText())))
    }

    @AfterTest
    fun uninstallTheFullBook() = OpeningBook.uninstall()

    private fun line(id: String, s: Spoken) =
        "$id ${s.ply} ${if (s.spec.insight?.isPlayer == true) "eu" else "ele"} ${s.spec.event ?: "-"} ${s.spec.intent} ${s.spec.focus?.concept ?: "-"} ${s.spec.detail ?: "-"}"

    private suspend fun all() = Golden.games.map { Golden.replay(it.id) }

    /** O que o diretor diz em cada lance das 3 partidas, conferido linha a linha com `golden/falas.txt` (revisado contra as tabelas da seção 8). */
    @Test
    fun theThreeGamesSayWhatTheSnapshotExpects() = runTest(timeout = 5.minutes) {
        val actual = all().flatMap { r -> r.spoken.map { line(r.game.id, it) } }
        System.getenv("GOLDEN_UPDATE")?.let { File(it, "falas.txt").writeText(actual.joinToString("\n", postfix = "\n")); return@runTest }
        val expected = GoldenGamesTest::class.java.getResourceAsStream("/golden/falas.txt")!!.readBytes().decodeToString().trim().lines()
        assertEquals(expected, actual, "falas diferentes do esperado; se a mudança é de propósito, regrave com GOLDEN_UPDATE=<pasta golden> e revise o diff")
    }

    @Test
    fun metricsOfSection36() = runTest(timeout = 5.minutes) {
        val m = Section36(all())
        println("GOLDEN-METRICS\n" + m.summary())
        assertTrue(m.rate in 0.18..0.30, "falas por meio-lance fora de 18%–30%: ${"%.1f".format(m.rate * 100)}%")
        for (r in m.replays) assertTrue(r.spoken.size.toDouble() / r.plies in 0.05..0.35, "${r.game.id}: ${r.spoken.size} falas em ${r.plies}")
        assertEquals(0, m.genericCount, "fala genérica")
        assertEquals(0, m.praiseWhenLost, "elogio com o jogador quase perdido")
    }

    /** O pacote de casos de ouro da seção 8.4: cada um é uma linha da tabela da spec reproduzida com as análises reais. */
    @Test
    fun gameAFindsTheMistakeTheTacticPairAndTheMate() = runTest(timeout = 5.minutes) {
        val a = Golden.replay("L97oJWw4")
        assertEquals(CommentaryEvent.P6, a.spoken.first().spec.event, "o nome da abertura abre a conversa")
        assertTrue(a.spoken.first().ply <= 7, "1.e4 e5 2.Cf3 ou 3.d4: ${a.spoken.first().ply}")
        assertEquals(CommentaryEvent.P7, a.at(11)?.spec?.event, "saiu do livro")
        assertEquals(CommentaryEvent.F2, a.at(23)?.spec?.event, "12.Bc4: a posição ficou difícil")
        assertEquals(CommentaryEvent.E1, a.at(13)?.spec?.event, "7.e6: o peão de graça")
        assertEquals(Intent.TEACH, a.at(13)?.spec?.intent)
        assertEquals(CommentaryEvent.T1, a.at(19)?.spec?.event, "10.Bg5: a cravada")
        assertEquals(CommentaryEvent.A2, a.at(26)?.spec?.event, "13...d4: ameaça nova do tutor")
        // O par da seção 8.4: o tutor deixa uma tática (T2), o jogador a acha (T1) e o tutor avisa o mate (A1).
        assertEquals(CommentaryEvent.T2, a.at(40)?.spec?.event, "20...Dxe6: dica de tática")
        assertEquals(CommentaryEvent.T1, a.at(41)?.spec?.event, "21.Cg6+: o garfo")
        assertEquals(CommentaryEvent.A1, a.at(42)?.spec?.event, "21...Rg8: mate em dois contra o jogador")
        assertEquals("mate2", a.at(42)?.spec?.detail)
        // O teto de táticas não corta o melhor lance da partida: o mate final fala.
        assertEquals(CommentaryEvent.T1, a.spoken.last().spec.event)
        assertEquals(105, a.spoken.last().ply)
        assertEquals(Intent.PRAISE, a.spoken.last().spec.intent)
    }

    @Test
    fun gameBSupportsInsteadOfPraisingOnceTheGameIsLost() = runTest(timeout = 5.minutes) {
        val b = Golden.replay("RTKlY8qY")
        assertEquals(CommentaryEvent.E1, b.at(16)?.spec?.event, "8...Ce5: a peça solta que decide a partida")
        val after = b.spoken.filter { it.ply > 16 }
        assertTrue(after.none { it.spec.event == CommentaryEvent.T1 || it.spec.intent == Intent.PRAISE }, "elogio depois de perdida")
        assertEquals(CommentaryEvent.P6, b.at(2)?.spec?.event, "1...d5: Defesa Escandinava")
        assertEquals(CommentaryEvent.P7, b.spoken.first { it.spec.event == CommentaryEvent.P7 }.spec.event, "saímos da teoria")
        assertEquals(CommentaryEvent.F2, b.at(20)?.spec?.event, "10...Bg4: a posição ficou difícil")
        assertEquals("worse", b.at(20)?.spec?.detail)
        // Continuando perdido, o aviso de estado volta só a cada 22 meios-lances.
        val states = b.spoken.filter { it.spec.event == CommentaryEvent.F2 }.map { it.ply }
        assertTrue(states.zipWithNext().all { (x, y) -> y - x >= 22 }, "F2 repetido antes de 22 plies: $states")
        assertEquals(CommentaryEvent.F1, b.at(47)?.spec?.event, "24.Dxd8+: o final")
        assertEquals(CommentaryEvent.P1, b.at(78)?.spec?.event, "39...Tf6: o rei vira peça de ataque no final")
    }

    @Test
    fun gameCExplainsTheErrorsByTheirCause() = runTest(timeout = 5.minutes) {
        val c = Golden.replay("48pqG1UH")
        assertEquals(CommentaryEvent.P7, c.at(6)?.spec?.event, "3...e6: saímos da teoria (a spec marcava 2...c6; o livro do app vai um lance a mais)")
        assertEquals(CommentaryEvent.A2, c.at(17)?.spec?.event, "9.dxc5: ameaça do tutor")
        assertEquals(CommentaryEvent.F1, c.at(21)?.spec?.event, "o meio-jogo espera a janela de rotina e entra no lance 21 (a troca 11...exd5 perde a vez)")
        assertEquals(CommentaryEvent.E2, c.at(30)?.spec?.event, "15...C7f6: imprecisão")
        assertEquals(CommentaryEvent.T3, c.at(38)?.spec?.event, "19...Cxd5: tinha peça solta para pegar")
        assertEquals(CommentaryEvent.E1, c.at(44)?.spec?.event, "22...Bd6")
        assertEquals(CommentaryEvent.F2, c.at(55)?.spec?.event, "28.Df4: você está melhor")
        assertEquals("better", c.at(55)?.spec?.detail)
        assertEquals(Concept.MISSED_HANGING, c.at(56)?.spec?.focus?.concept, "28...Bxg2 deixou uma peça de graça")
        assertEquals(CommentaryEvent.E1, c.at(56)?.spec?.event, "28...Bxg2: o erro é explicado pela causa")
        assertEquals(CommentaryEvent.E1, c.at(60)?.spec?.event, "30...Tf8: a torre solta")
        assertEquals(Intent.HANGING, c.at(60)?.spec?.intent, "peça pendurada: aviso na hora, sem pausa de ensino")
        assertEquals(CommentaryEvent.T3, c.at(68)?.spec?.event, "34...Rf7")
    }

    @Test
    fun theDirectorNeverSpeaksTwiceOnTheSameMoveAndNeverOnTutorMovesWithPlayerEvents() = runTest(timeout = 5.minutes) {
        for (r in all()) {
            assertEquals(r.spoken.map { it.ply }.distinct(), r.spoken.map { it.ply }, "duas falas no mesmo lance em ${r.game.id}")
            for (s in r.spoken) {
                val tutor = s.spec.insight?.isPlayer == false
                val playerOnly = setOf(CommentaryEvent.E1, CommentaryEvent.E2, CommentaryEvent.T1, CommentaryEvent.T3, CommentaryEvent.P1, CommentaryEvent.P2, CommentaryEvent.P6, CommentaryEvent.P7)
                assertTrue(!(tutor && s.spec.event in playerOnly), "${r.game.id} ${s.ply}: evento do jogador num lance do tutor (${s.spec.event})")
            }
        }
    }
}

package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.read.MaterialClass
import app.chesstier.coach.read.PositionRead
import app.chesstier.coach.read.WinState
import app.chesstier.coach.reaction.Expression
import app.chesstier.coach.reaction.Expression.*
import app.chesstier.coach.reaction.ReactionEngine
import app.chesstier.coach.reaction.ReactionRules
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.coach.writer.VoiceClip
import app.chesstier.coach.writer.VoiceLine
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Motor de reações (#622): evento/estado → expressão, prioridade, anti-piscar e sincronia com a fala. */
class ReactionEngineTest {
    private fun read(win: Double, swing: Double = 0.0, mateIn: Int? = null) = PositionRead(
        phase = CoachPhase.MIDDLEGAME, materialPawns = 0, materialClass = MaterialClass.EQUAL, winPct = win, swing = swing,
        state = WinState.of(win), flips = 0, threat = null, motif = null, availableMotif = null, mateIn = mateIn,
    )

    private fun insight(
        isPlayer: Boolean = true, quality: MoveQuality = MoveQuality.GOOD, san: String = "Nf3",
        concepts: List<Concept> = emptyList(), read: PositionRead? = read(50.0),
    ) = MoveInsight(
        ply = 10, mover = Side.WHITE, isPlayer = isPlayer, piece = PieceType.KNIGHT, from = "g1", to = "f3", san = san,
        quality = quality, concepts = concepts.map { ConceptHit(it) }, missed = emptyList(), refutation = null,
        phase = CoachPhase.MIDDLEGAME, read = read,
    )

    private fun spec(intent: Intent, event: CommentaryEvent? = null, detail: String? = null, i: MoveInsight? = null) =
        UtteranceSpec(intent, insight = i, detail = detail, event = event)

    private fun first(cue: app.chesstier.coach.reaction.Cue?) = cue?.steps?.first()?.expression

    // ---------- Tabela: estado do jogo → expressão ----------

    @Test
    fun moveStateTable() {
        val cases: List<Triple<String, MoveInsight, Expression?>> = listOf(
            Triple("erro grave com a partida equilibrada", insight(quality = MoveQuality.BLUNDER, read = read(45.0)), WORRIED),
            Triple("erro grave e a Sarah ganha vantagem", insight(quality = MoveQuality.BLUNDER, read = read(25.0)), CHALLENGING),
            Triple("peça solta deixada", insight(quality = MoveQuality.MISTAKE, concepts = listOf(Concept.HANGS_PIECE), read = read(40.0)), WORRIED),
            Triple("Sarah perde peça de graça", insight(concepts = listOf(Concept.CAPTURES_HANGING)), ANGRY),
            Triple("mate do jogador na linha depois do lance dela", insight(isPlayer = false, read = read(95.0, mateIn = 2)), SCARED),
            Triple("jogador cria ameaça de mate", insight(concepts = listOf(Concept.MATE_THREAT)), SCARED),
            Triple("vantagem clara da Sarah", insight(read = read(20.0)), CONFIDENT),
            Triple("jogador muito melhor", insight(read = read(90.0)), WORRIED),
            Triple("erro grave do tutor", insight(isPlayer = false, quality = MoveQuality.BLUNDER, read = read(60.0)), WORRIED),
            Triple("lance normal equilibrado", insight(), null),
        )
        for ((name, i, expected) in cases) assertEquals(expected, first(ReactionRules.forMove(i)), name)
    }

    /** #625: lance bom do jogador não tem fala (sem elogio genérico), mas o rosto reage por ~1,2 s e volta ao neutro. */
    @Test
    fun aGoodPlayerMoveReactsForAboutAsecondAndAHalfWithoutSpeech() {
        for (q in listOf(MoveQuality.BEST, MoveQuality.EXCELLENT, MoveQuality.ONLY_MOVE)) {
            val cue = ReactionRules.forMove(insight(quality = q))
            assertTrue(first(cue) == CELEBRATING || first(cue) == SURPRISED, "$q: ${first(cue)}")
            val engine = ReactionEngine()
            engine.onMove(insight(quality = q), 0)
            assertTrue(engine.expressionAt(100) != NEUTRAL, "$q reage logo")
            assertTrue(engine.expressionAt(1_100) != NEUTRAL, "$q ainda reage perto de 1,2 s")
            assertEquals(NEUTRAL, engine.expressionAt(2_500), "$q volta ao neutro")
        }
        assertNull(ReactionRules.forMove(insight(quality = MoveQuality.GOOD)))
        assertNull(ReactionRules.forMove(insight(isPlayer = false, quality = MoveQuality.BEST)))
    }

    @Test
    fun theSeverePlayerErrorBeatsTheAdvantageMood() {
        val cue = ReactionRules.forMove(insight(quality = MoveQuality.BLUNDER, read = read(20.0)))
        assertEquals(CHALLENGING, first(cue))
    }

    // ---------- Tabela: evento do comentarista → expressão ----------

    @Test
    fun utteranceTable() {
        val cases: List<Pair<UtteranceSpec, Expression?>> = listOf(
            spec(Intent.PRAISE, CommentaryEvent.T1) to SURPRISED,
            spec(Intent.HINT_TACTIC, CommentaryEvent.T2, "mate2") to SCARED,
            spec(Intent.ALERT_MATE, CommentaryEvent.A1, "mate2") to CHALLENGING,
            spec(Intent.ALERT_THREAT, CommentaryEvent.A2, "captura") to CHALLENGING,
            spec(Intent.LESSON_TACTIC, CommentaryEvent.T4) to CONFIDENT,
            spec(Intent.TURNAROUND, CommentaryEvent.F3, "good") to SURPRISED,
            spec(Intent.TURNAROUND, CommentaryEvent.F3, "bad") to CONFIDENT,
            spec(Intent.GAME_STATE, CommentaryEvent.F2, "worse") to CONFIDENT,
            spec(Intent.START) to WELCOMING,
            spec(Intent.RESUME) to WELCOMING,
            spec(Intent.GAME_OVER, CommentaryEvent.G1, "vitoria:mate") to CELEBRATING,
            spec(Intent.GAME_OVER, CommentaryEvent.G1, "empate:acordo") to NEUTRAL,
            spec(Intent.GAME_OVER, CommentaryEvent.G1, "derrota:mate") to WELCOMING,
            spec(Intent.PHASE_TIP, CommentaryEvent.F6, "OPENING") to null,
        )
        for ((s, expected) in cases) assertEquals(expected, first(ReactionRules.forUtterance(s, null)), "${s.intent} ${s.detail}")
    }

    @Test
    fun theTacticFoundIsSurpriseThenCelebration() {
        val steps = ReactionRules.forUtterance(spec(Intent.PRAISE, CommentaryEvent.T1), null)!!.steps
        assertEquals(listOf(SURPRISED, CELEBRATING), steps.map { it.expression })
    }

    @Test
    fun theWinOfThePlayerIsCelebrationAndTheDrawIsNeutral() {
        assertEquals(CELEBRATING, ReactionRules.forGameOver(1.0).steps.last().expression)
        assertEquals(NEUTRAL, ReactionRules.forGameOver(0.5).steps.last().expression)
        assertEquals(WELCOMING, ReactionRules.forGameOver(0.0).steps.last().expression)
    }

    // ---------- A tag de voz da fala ----------

    @Test
    fun voiceTagsMapToExpressions() {
        val table = mapOf(
            "warm" to WELCOMING, "concerned" to WORRIED, "excited" to CELEBRATING, "happy" to CELEBRATING,
            "thoughtful" to THINKING, "playful" to CONFIDENT, "calm" to NEUTRAL,
        )
        for ((tag, expected) in table) assertEquals(expected, ReactionRules.fromTag(tag), tag)
        assertNull(ReactionRules.fromTag("whispering"))
        assertNull(ReactionRules.fromTag(null))
    }

    @Test
    fun tagFillsInWhenNoEventRuleApplies() {
        val line = VoiceLine(listOf(VoiceClip("PLANO.x.1", "Boa ideia.", tag = "excited")))
        assertEquals(CELEBRATING, first(ReactionRules.forUtterance(spec(Intent.OPINION), line)))
    }

    @Test
    fun explicitExpressionOfTheLineBeatsEventAndTag() {
        val line = VoiceLine(listOf(VoiceClip("TATICA.garfo.1", "Olha só.", tag = "excited", expression = "challenging")))
        assertEquals(CHALLENGING, first(ReactionRules.forUtterance(spec(Intent.PRAISE, CommentaryEvent.T1), line)))
    }

    @Test
    fun flourishDoesNotDecideTheExpressionOnlyThePhraseDoes() {
        val line = VoiceLine(listOf(VoiceClip("BORDAO.alerta.1", "Miau!", tag = "excited"), VoiceClip("PLANO.x.1", "Calma.", tag = "calm")))
        assertEquals(NEUTRAL, first(ReactionRules.forUtterance(spec(Intent.OPINION), line)))
    }

    @Test
    fun catalogReadsTagAndExpressionAndRejectsUnknownOnes() {
        val ok = EventCatalog.parse("""{"eventos":[{"id":"A.b.1","texto":"Oi.","tag":"warm","expressao":"welcoming"},{"id":"A.b.2","texto":"Tchau."}]}""")
        assertEquals("warm", ok["A.b.1"]!!.tag)
        assertEquals("welcoming", ok["A.b.1"]!!.expression)
        assertNull(ok["A.b.2"]!!.tag)
        assertFailsWith<IllegalArgumentException> { EventCatalog.parse("""{"eventos":[{"id":"A.b.1","texto":"Oi.","expressao":"sorrindo"}]}""") }
    }

    // ---------- Motor: tempo, prioridade, anti-piscar ----------

    @Test
    fun startsNeutralAndReturnsToNeutralAfterTheHold() {
        val e = ReactionEngine()
        assertEquals(NEUTRAL, e.expressionAt(0))
        e.onMove(insight(quality = MoveQuality.BLUNDER, read = read(45.0)), nowMs = 0)
        assertEquals(WORRIED, e.expressionAt(0))
        assertEquals(WORRIED, e.expressionAt(2_000))
        assertEquals(NEUTRAL, e.expressionAt(10_000))
        assertTrue(e.idle(10_000))
    }

    @Test
    fun noBlinkEachExpressionStaysAtLeastMinHold() {
        val e = ReactionEngine(minHoldMs = 1_200)
        e.onMove(insight(concepts = listOf(Concept.CAPTURES_HANGING)), nowMs = 0) // irada (curta)
        assertEquals(ANGRY, e.expressionAt(0))
        e.react(ReactionRules.forGameOver(1.0), nowMs = 100) // prioridade maior, mas a irada ainda não completou 1,2 s
        assertEquals(ANGRY, e.expressionAt(600))
        assertEquals(ANGRY, e.expressionAt(1_100))
        assertEquals(CELEBRATING, e.expressionAt(1_250))
    }

    @Test
    fun lowerPriorityCueDoesNotInterruptAHigherOne() {
        val e = ReactionEngine()
        e.onMove(insight(isPlayer = false, read = read(95.0, mateIn = 2)), nowMs = 0) // com medo
        e.onMove(insight(read = read(20.0)), nowMs = 1_500) // confiante (prioridade menor)
        assertEquals(SCARED, e.expressionAt(1_600))
    }

    @Test
    fun theSameExpressionAgainDoesNotChangeTheImageOnlyExtendsIt() {
        val e = ReactionEngine()
        val blunder = insight(quality = MoveQuality.BLUNDER, read = read(45.0))
        e.onMove(blunder, 0)
        e.onMove(blunder, 2_000)
        assertEquals(WORRIED, e.expressionAt(2_100))
        assertEquals(WORRIED, e.expressionAt(4_000)) // a 2ª ativação prolongou a 1ª
    }

    @Test
    fun thinkingIsTheBaselineWhileTheEngineWaitsAndYieldsToReactions() {
        val e = ReactionEngine()
        e.onThinking(true, 0)
        assertEquals(THINKING, e.expressionAt(2_000))
        e.onMove(insight(quality = MoveQuality.BLUNDER, read = read(45.0)), 3_000)
        assertEquals(WORRIED, e.expressionAt(3_000))
        assertEquals(THINKING, e.expressionAt(9_000)) // a reação acabou e o motor ainda pensa
        e.onThinking(false, 9_000)
        assertEquals(NEUTRAL, e.expressionAt(11_000))
    }

    @Test
    fun resetGoesBackToNeutral() {
        val e = ReactionEngine()
        e.onThinking(true, 0)
        e.onMove(insight(quality = MoveQuality.BLUNDER, read = read(45.0)), 0)
        e.reset(5_000)
        assertEquals(NEUTRAL, e.expressionAt(5_000))
    }

    // ---------- Sincronia com a fala ----------

    @Test
    fun theExpressionOfALineSwitchesAtTheStartOfItsAudio() {
        val e = ReactionEngine()
        val line = VoiceLine(listOf(VoiceClip("ERRO.pendurada.1", "Cuidado com essa peça.", tag = "concerned")))
        assertEquals(NEUTRAL, e.expressionAt(4_000))
        e.onUtterance(spec(Intent.WARN, CommentaryEvent.E1), line, nowMs = 4_000) // o instante em que o áudio começa
        assertEquals(WORRIED, e.expressionAt(4_000))
        assertEquals(NEUTRAL, e.expressionAt(12_000)) // e volta ao neutro depois da fala
    }

    @Test
    fun aSpokenCueWithoutAnExpressionLeavesTheFaceAlone() {
        val e = ReactionEngine()
        e.onUtterance(spec(Intent.PHASE_TIP, CommentaryEvent.F6, "OPENING"), null, nowMs = 0)
        assertEquals(NEUTRAL, e.expressionAt(0))
    }

    @Test
    fun theWholeGameShowsAtLeastFiveExpressions() {
        val e = ReactionEngine()
        val seen = linkedSetOf<Expression>()
        var t = 0L
        fun tick() { repeat(80) { seen += e.expressionAt(t); t += 100 } }
        e.onUtterance(spec(Intent.START), null, t); tick()
        e.onThinking(true, t); tick(); e.onThinking(false, t)
        e.onMove(insight(quality = MoveQuality.BLUNDER, read = read(45.0)), t); tick()
        e.onMove(insight(isPlayer = false, read = read(95.0, mateIn = 2)), t); tick()
        e.onUtterance(spec(Intent.PRAISE, CommentaryEvent.T1), null, t); tick()
        e.onMove(insight(read = read(20.0)), t); tick()
        assertTrue(seen.size >= 5, "só viu $seen")
        assertTrue(listOf(WELCOMING, THINKING, WORRIED, SCARED, SURPRISED, CELEBRATING, CONFIDENT).all { it in seen }, "$seen")
    }
}

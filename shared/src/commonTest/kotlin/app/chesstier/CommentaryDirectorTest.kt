package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.CommentaryEvent.*
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.explain.MoveRef
import app.chesstier.coach.read.MaterialClass
import app.chesstier.coach.read.PositionRead
import app.chesstier.coach.read.WinState
import app.chesstier.coach.threat.Threat
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.Motif
import app.chesstier.insight.MotifHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Spec #561, seção 3: cada evento tem teste de detecção, prioridade e cooldown. O jogador é o das brancas (plies ímpares). */
class CommentaryDirectorTest {
    private fun read(
        win: Double = 50.0,
        swing: Double = 0.0,
        phase: CoachPhase = CoachPhase.MIDDLEGAME,
        material: Int = 0,
        flips: Int = 0,
        threat: Threat? = null,
        available: MotifHit? = null,
        mateIn: Int? = null,
        pieces: Int = 20,
    ) = PositionRead(
        phase, material, MaterialClass.of(material), win, swing, WinState.of(win), flips, threat, null, available, mateIn, pieces,
    )

    private fun mv(
        ply: Int,
        vararg concepts: Concept,
        quality: MoveQuality = MoveQuality.GOOD,
        read: PositionRead? = read(),
        san: String = "Nf3",
        to: String = "f3",
        piece: PieceType = PieceType.KNIGHT,
        missed: List<Concept> = emptyList(),
        why: List<MoveExplanation> = emptyList(),
        refutation: List<String>? = null,
        details: Map<Concept, String> = emptyMap(),
    ) = MoveInsight(
        ply = ply,
        mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK,
        isPlayer = ply % 2 == 1,
        piece = piece,
        from = "g1",
        to = to,
        san = san,
        quality = quality,
        concepts = concepts.map { ConceptHit(it, listOf(to), detail = details[it]) }.sortedByDescending { it.weight },
        missed = missed.map { ConceptHit(it, listOf("c3", "e4")) },
        refutation = refutation,
        phase = read?.phase ?: CoachPhase.MIDDLEGAME,
        explanations = why,
        read = read,
    )

    private fun director(frequency: CoachFrequency = CoachFrequency.NORMAL, mode: TeachMode = TeachMode.ALWAYS) =
        CommentaryDirector(CoachVoice(), random = Random(1)).also { it.frequency = frequency; it.teachMode = mode }

    private fun threat(gain: Int = 400, mateIn: Int? = null, target: String = "e5") =
        Threat(target, Move.fromUci("a1a2")!!, gain, mateIn != null, mateIn)

    private fun hit(motif: Motif, mateIn: Int? = null) = MotifHit(motif, "g1f3", listOf("f3"), 0, mateIn)

    private fun assertEvent(spec: UtteranceSpec?, event: CommentaryEvent, intent: Intent? = null, priority: Int? = null) {
        assertNotNull(spec, "esperava fala do evento $event")
        assertEquals(event, spec.event)
        if (intent != null) assertEquals(intent, spec.intent)
        if (priority != null) assertEquals(priority, spec.priority)
    }

    private fun assertNotEvent(spec: UtteranceSpec?, event: CommentaryEvent) =
        assertTrue(spec?.event != event, "não esperava o evento $event, veio ${spec?.event}")

    // ---------- A1 mate contra ----------

    @Test fun a1MateAgainstSpeaksWithPriority98() {
        val d = director()
        assertEvent(d.onMove(mv(2, read = read(threat = threat(mateIn = 2)))), A1, Intent.ALERT_MATE, 98)
    }

    @Test fun a1IgnoresTheWindowButWaitsFourPlies() {
        val d = director()
        d.onMove(mv(1, Concept.FORK, read = read()))                    // fala logo antes
        assertEvent(d.onMove(mv(2, read = read(threat = threat(mateIn = 1)))), A1)
        assertNull(d.onMove(mv(4, read = read(threat = threat(mateIn = 1)))))   // 2 plies depois
        assertEvent(d.onMove(mv(6, read = read(threat = threat(mateIn = 1)))), A1) // 4 plies depois
    }

    @Test fun a1NeedsADefense() {
        // Chance de 0%: a melhor linha do jogador já é mate contra, não há o que evitar. Perdido mas com defesa (5%) ainda avisa.
        assertNotEvent(director().onMove(mv(2, read = read(win = 0.0, threat = threat(mateIn = 1)))), A1)
        assertEvent(director().onMove(mv(2, read = read(win = 5.0, threat = threat(mateIn = 1)))), A1)
    }

    @Test fun a1SpeaksEvenInNeverMode() {
        assertEvent(director(mode = TeachMode.NEVER).onMove(mv(2, read = read(threat = threat(mateIn = 3)))), A1)
    }

    @Test fun a1OnlyMateInOneToThree() {
        assertNull(director().onMove(mv(2, read = read(threat = threat(mateIn = 4)))))
    }

    // ---------- A2 ameaça ----------

    @Test fun a2ThreatSpeaksWithPriority85() {
        assertEvent(director().onMove(mv(2, read = read(threat = threat(400)))), A2, Intent.ALERT_THREAT, 85)
    }

    @Test fun a2NeedsGainOf300() {
        assertNull(director().onMove(mv(2, read = read(threat = threat(250)))))
    }

    @Test fun a2OnlyWhenPlayerIsBetween30And90() {
        assertNotEvent(director().onMove(mv(2, read = read(win = 25.0, threat = threat()))), A2)
        assertNotEvent(director().onMove(mv(2, read = read(win = 95.0, threat = threat()))), A2)
    }

    @Test fun a2LimiterOfSixPliesAndNewThreatOnly() {
        val d = director()
        assertEvent(d.onMove(mv(2, read = read(threat = threat(target = "e5")))), A2)
        assertNull(d.onMove(mv(4, read = read(threat = threat(target = "d4")))))     // 2 plies: limitador
        assertEvent(d.onMove(mv(8, read = read(threat = threat(target = "d4")))), A2) // 6 plies depois
        assertNull(d.onMove(mv(16, read = read(threat = threat(target = "d4")))))     // a mesma ameaça: não é nova
    }

    @Test fun a2SpeaksInEveryMode() {
        assertEvent(director(mode = TeachMode.NEVER).onMove(mv(2, read = read(threat = threat()))), A2)
        assertEvent(director(mode = TeachMode.BLUNDERS).onMove(mv(2, read = read(threat = threat()))), A2)
    }

    @Test fun a2RespectsTheMinimumGapOfTwoPliesFromTheLastSpeech() {
        val d = director()
        d.onMove(mv(1, Concept.FORK))
        assertNull(d.onMove(mv(2, read = read(threat = threat()))), "L: ≥ 2 plies desde a última fala")
    }

    // ---------- E1 erro grave ----------

    @Test fun e1BlunderSpeaksWithPriority100AndMistakeWith95() {
        assertEquals(100, director().onMove(mv(1, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER, read = read(swing = -40.0)))?.priority)
        val m = director().onMove(mv(1, quality = MoveQuality.MISTAKE, why = listOf(blame()), read = read(swing = -25.0)))
        assertEvent(m, E1, priority = 95)
    }

    @Test fun e1HangingPieceIsSevereWhateverTheQuality() {
        assertEvent(director().onMove(mv(1, Concept.HANGS_PIECE, quality = MoveQuality.GOOD)), E1)
    }

    @Test fun e1AlwaysSpeaksEvenRightAfterAnotherSpeech() {
        val d = director()
        d.onMove(mv(1, Concept.FORK))
        assertEvent(d.onMove(mv(3, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER)), E1)
    }

    @Test fun e1SecondMistakeWithinFourPliesIsSilentButBlunderIsNot() {
        val d = director()
        assertEvent(d.onMove(mv(1, quality = MoveQuality.MISTAKE, why = listOf(blame()))), E1)
        assertNull(d.onMove(mv(3, quality = MoveQuality.MISTAKE, why = listOf(blame()))))
        assertEvent(d.onMove(mv(5, quality = MoveQuality.BLUNDER, why = listOf(blame()))), E1)
    }

    @Test fun e1SpeaksInEveryMode() {
        val blunder = mv(1, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER)
        assertEvent(director(mode = TeachMode.BLUNDERS).onMove(blunder), E1)
        assertEvent(director(mode = TeachMode.NEVER).onMove(blunder), E1)
    }

    @Test fun e1BlunderWithRefutationStillTeaches() {
        val spec = director().onMove(mv(5, Concept.HANGS_PIECE, quality = MoveQuality.BLUNDER, refutation = listOf("c8g4")))
        assertEquals(Intent.TEACH, spec?.intent)
        assertEquals(E1, spec?.event)
    }

    private fun blame() = MoveExplanation.BetterWas(MoveRef(PieceType.KNIGHT, "g1", "f3"), Concept.FORK)

    // ---------- E2 imprecisão ----------

    @Test fun e2InaccuracyWithReasonSpeaksWithPriority70() {
        assertEvent(director().onMove(mv(1, quality = MoveQuality.INACCURACY, why = listOf(blame()), read = read(win = 60.0))), E2, priority = 70)
    }

    @Test fun e2NeedsAReasonAndMoreThan25Percent() {
        assertNull(director().onMove(mv(1, quality = MoveQuality.INACCURACY, read = read(win = 60.0))))
        assertNotEvent(director().onMove(mv(1, quality = MoveQuality.INACCURACY, why = listOf(blame()), read = read(win = 20.0))), E2)
    }

    @Test fun e2CooldownOfEightPlies() {
        val d = director()
        assertEvent(d.onMove(mv(1, quality = MoveQuality.INACCURACY, why = listOf(blame()))), E2)
        assertNull(d.onMove(mv(5, quality = MoveQuality.INACCURACY, why = listOf(blame()))))
        assertEvent(d.onMove(mv(9, quality = MoveQuality.INACCURACY, why = listOf(blame()))), E2)
    }

    // ---------- T1 tática executada ----------

    @Test fun t1ForkSpeaksWithPriority80() {
        assertEvent(director().onMove(mv(1, Concept.FORK)), T1, Intent.PRAISE, 80)
    }

    @Test fun t1MateHasPriority100() {
        assertEvent(director().onMove(mv(1, Concept.CHECKMATE)), T1, Intent.PRAISE, 100)
    }

    @Test fun t1NotWhenTheMoveWorsenedTheChance() {
        assertNull(director().onMove(mv(1, Concept.FORK, read = read(swing = -10.0))))
        assertNull(director().onMove(mv(1, Concept.FORK, quality = MoveQuality.INACCURACY, read = read(swing = 0.0))))
    }

    @Test fun t1InABadPositionNeedsAGainOfSixPoints() {
        assertNotEvent(director().onMove(mv(1, Concept.FORK, read = read(win = 20.0, swing = 3.0))), T1)
        assertEvent(director().onMove(mv(1, Concept.FORK, read = read(win = 20.0, swing = 8.0))), T1)
    }

    @Test fun t1CooldownOfEightPliesPerMotif() {
        val d = director()
        assertEvent(d.onMove(mv(1, Concept.FORK)), T1)
        assertNull(d.onMove(mv(5, Concept.FORK)))
        assertEvent(d.onMove(mv(9, Concept.FORK)), T1)
        assertEvent(director().also { it.onMove(mv(1, Concept.FORK)) }.onMove(mv(5, Concept.SKEWER)), T1) // outro motivo, outro cooldown
    }

    @Test fun t1ReplacesGenericPraise() {
        assertNull(director().onMove(mv(1, quality = MoveQuality.BEST)), "lance bom sem acontecimento fica em silêncio")
    }

    // ---------- T2 tática disponível ----------

    @Test fun t2HintAfterTutorMoveOnlyInAlwaysMode() {
        val r = read(available = hit(Motif.FORK))
        assertEvent(director().onMove(mv(2, read = r)), T2, Intent.HINT_TACTIC, 70)
        assertNull(director(mode = TeachMode.BLUNDERS).onMove(mv(2, read = r)))
        assertNull(director(mode = TeachMode.NEVER).onMove(mv(2, read = r)))
    }

    @Test fun t2CooldownOfTwelvePliesAndMaxThreePerGame() {
        val d = director()
        val r = read(available = hit(Motif.FORK))
        assertEvent(d.onMove(mv(2, read = r)), T2)
        assertNull(d.onMove(mv(8, read = r)))
        assertEvent(d.onMove(mv(14, read = r)), T2)
        assertEvent(d.onMove(mv(28, read = r)), T2)
        assertNull(d.onMove(mv(42, read = r)), "máximo de 3 dicas por partida")
    }

    @Test fun t2MateHintHasPriority92AndItsOwnCooldownOfTen() {
        val d = director()
        val r = read(mateIn = 2, available = hit(Motif.MATE_IN_N, 2))
        assertEvent(d.onMove(mv(2, read = r)), T2, Intent.HINT_TACTIC, 92)
        assertNull(d.onMove(mv(8, read = r)))
        assertEvent(d.onMove(mv(12, read = r)), T2, priority = 92)
    }

    @Test fun t2MateHintOnlyInAlwaysModeToo() {
        assertNull(director(mode = TeachMode.BLUNDERS).onMove(mv(2, read = read(mateIn = 2, available = hit(Motif.MATE_IN_N, 2)))))
    }

    // ---------- T3 tática perdida ----------

    @Test fun t3MissedTacticSpeaksWithPriority85() {
        val spec = director().onMove(mv(1, quality = MoveQuality.INACCURACY, missed = listOf(Concept.FORK), read = read(win = 60.0, swing = -12.0)))
        assertEvent(spec, T3, Intent.MISSED, 85)
    }

    @Test fun t3NeedsThePreviousChanceAbove5() {
        // A chance de antes era swing negativo sobre 8%: 8 + 12 = ainda perdida antes (win 3 depois do swing -4 => antes 7).
        assertNotEvent(director().onMove(mv(1, quality = MoveQuality.INACCURACY, missed = listOf(Concept.FORK), read = read(win = 1.0, swing = -4.0))), T3)
    }

    // ---------- T4 tática do tutor ----------

    @Test fun t4TutorTacticIsALessonWhenTheChanceDrops() {
        assertEvent(director().onMove(mv(2, Concept.FORK, read = read(swing = -10.0))), T4, Intent.LESSON_TACTIC, 60)
    }

    @Test fun t4NeedsADropOfEightPointsOrMaterial() {
        assertNull(director().onMove(mv(2, Concept.FORK, read = read(swing = -2.0))))
    }

    @Test fun t4CooldownOfEightPliesPerMotif() {
        val d = director()
        assertEvent(d.onMove(mv(2, Concept.PIN, read = read(swing = -10.0))), T4)
        assertNull(d.onMove(mv(6, Concept.PIN, read = read(swing = -10.0))))
    }

    // ---------- P1 plano típico ----------

    @Test fun p1PlanSpeaksWithPriority55() {
        assertEvent(director().onMove(mv(1, Concept.ROOK_OPEN_FILE)), P1, Intent.EXPLAIN_CONCEPT, 55)
    }

    @Test fun p1CooldownOf12AndMaxTwoPerConceptPerGame() {
        val d = director()
        assertEvent(d.onMove(mv(1, Concept.ROOK_OPEN_FILE)), P1)
        assertNull(d.onMove(mv(9, Concept.ROOK_OPEN_FILE)))
        assertEvent(d.onMove(mv(13, Concept.ROOK_OPEN_FILE)), P1)
        assertNotEvent(d.onMove(mv(27, Concept.ROOK_OPEN_FILE)), P1)
    }

    @Test fun p1NotOnABadMove() {
        assertNull(director().onMove(mv(1, Concept.ROOK_OPEN_FILE, quality = MoveQuality.INACCURACY)))
    }

    // ---------- P2 peão passado ----------

    @Test fun p2PassedPawnOnSixthRankSpeaksWithPriority60() {
        assertEvent(director().onMove(mv(1, Concept.PASSED_PAWN_PUSH, san = "e6", to = "e6", piece = PieceType.PAWN)), P2, Intent.PASSED_PAWN, 60)
    }

    @Test fun p2PassedPawnOnFourthRankIsNotAdvancedEnough() {
        assertNull(director().onMove(mv(1, Concept.PASSED_PAWN_PUSH, san = "e4", to = "e4", piece = PieceType.PAWN)))
    }

    @Test fun p2AdvanceCooldownOfTenPliesKeepsTheSecondOneSilent() {
        // Gap de 6 plies: a janela da rotina (Normal = 4) já abriu, então só o cooldown de 10 do P2 segura o segundo avanço.
        val d = director()
        assertEvent(d.onMove(mv(1, Concept.PASSED_PAWN_PUSH, san = "e6", to = "e6", piece = PieceType.PAWN)), P2)
        assertNull(d.onMove(mv(7, Concept.PASSED_PAWN_PUSH, san = "d6", to = "d6", piece = PieceType.PAWN)), "2º avanço dentro de 10 plies")
        assertEvent(d.onMove(mv(11, Concept.PASSED_PAWN_PUSH, san = "d7", to = "d7", piece = PieceType.PAWN)), P2)
    }

    @Test fun p2PromotionHasPriority85AndAShortCooldown() {
        val d = director()
        assertEvent(d.onMove(mv(1, san = "e8=Q", to = "e8", piece = PieceType.PAWN)), P2, Intent.PASSED_PAWN, 85)
        assertNull(d.onMove(mv(3, san = "a8=Q", to = "a8", piece = PieceType.PAWN)))
        assertEvent(d.onMove(mv(5, san = "a8=Q", to = "a8", piece = PieceType.PAWN)), P2)
    }

    @Test fun p2TutorPromotionDoesNotSpeakHere() {
        assertNull(director().onMove(mv(2, san = "e1=Q", to = "e1", piece = PieceType.PAWN)))
    }

    // ---------- P4 roque ----------

    @Test fun p4FirstCastlingOfEachSideOnly() {
        val d = director()
        assertEvent(d.onMove(mv(9, Concept.CASTLES, san = "O-O", to = "g1", piece = PieceType.KING)), P4, Intent.CASTLE_NOTE, 45)
        assertEvent(d.onMove(mv(14, Concept.CASTLES, san = "O-O", to = "g8", piece = PieceType.KING, read = read())), P4, priority = 40)
        assertNull(d.onMove(mv(21, san = "O-O-O", to = "c1", piece = PieceType.KING)))
    }

    // ---------- P5 troca ----------

    @Test fun p5ExchangeWithEqualMaterialSpeaksWithPriority40() {
        val d = director()
        d.onMove(mv(2, san = "Bxe5", to = "e5", piece = PieceType.BISHOP, read = read(win = 50.0)))
        assertEvent(d.onMove(mv(3, san = "Nxe5", to = "e5", piece = PieceType.KNIGHT, read = read(win = 50.0))), P5, Intent.EXCHANGE, 40)
    }

    @Test fun p5QueenTradeHasPriority60() {
        val d = director()
        d.onMove(mv(2, san = "Qxd5", to = "d5", piece = PieceType.QUEEN))
        assertEvent(d.onMove(mv(3, san = "Qxd5", to = "d5", piece = PieceType.QUEEN)), P5, priority = 60)
    }

    @Test fun p5NeedsEqualMaterialAndEightPieces() {
        val d = director()
        d.onMove(mv(2, san = "Bxe5", to = "e5", piece = PieceType.BISHOP))
        assertNull(d.onMove(mv(3, san = "Nxe5", to = "e5", read = read(material = 3))))
        val e = director()
        e.onMove(mv(2, san = "Bxe5", to = "e5", piece = PieceType.BISHOP))
        assertNull(e.onMove(mv(3, san = "Nxe5", to = "e5", read = read(pieces = 6))))
    }

    @Test fun p5CooldownOfTenPlies() {
        val d = director()
        d.onMove(mv(2, san = "Bxe5", to = "e5", piece = PieceType.BISHOP))
        assertEvent(d.onMove(mv(3, san = "Nxe5", to = "e5")), P5)
        d.onMove(mv(6, san = "Bxc3", to = "c3", piece = PieceType.BISHOP))
        assertNull(d.onMove(mv(7, san = "Nxc3", to = "c3")))
    }

    // ---------- P6 e P7 abertura ----------

    @Test fun p6NamesEachOpeningFamilyOnce() {
        val d = director()
        val italian = mapOf(Concept.BOOK_OPENING to "Defesa Italiana")
        assertEvent(d.onMove(mv(5, Concept.BOOK_OPENING, details = italian, read = read(phase = CoachPhase.OPENING))), P6, Intent.NAME_OPENING, 60)
        assertNull(d.onMove(mv(9, Concept.BOOK_OPENING, details = mapOf(Concept.BOOK_OPENING to "Defesa Italiana: Giuoco Piano"), read = read(phase = CoachPhase.OPENING))))
    }

    // AC-TUT-06 (#740): ao entrar na família Italiana (3.Bc4, ply 5) o nome sai mesmo logo após o nome da família anterior (2.Cf3, ply 3);
    // dentro da mesma família o nome não se repete a cada lance.
    @Test fun ac_tut_06_p6NamesTheNewFamilyRightAfterThePreviousFamilyName() {
        val d = director()
        val opening = read(phase = CoachPhase.OPENING)
        fun book(ply: Int, name: String) = mv(ply, Concept.BOOK_OPENING, details = mapOf(Concept.BOOK_OPENING to name), read = opening)
        assertEvent(d.onMove(book(3, "Abertura do Cavalo do Rei")), P6, Intent.NAME_OPENING)
        val italian = d.onMove(book(5, "Abertura Italiana"))
        assertEvent(italian, P6, Intent.NAME_OPENING)
        assertEquals("Abertura Italiana", italian?.focus?.detail)
        assertNull(d.onMove(book(7, "Abertura Italiana: Giuoco Piano")))
        assertNull(d.onMove(book(9, "Abertura Italiana: Giuoco Piano")))
    }

    // AC-TUT-06 (#740), lances injetados: cada família é nomeada no lance que entra nela, mesmo logo após o nome da anterior.
    @Test fun ac_tut_06_ruyLopezIsNamedAtBb5RightAfterKingsKnight() {
        val d = director()
        val opening = read(phase = CoachPhase.OPENING)
        fun book(ply: Int, name: String) = mv(ply, Concept.BOOK_OPENING, details = mapOf(Concept.BOOK_OPENING to name), read = opening)
        assertEvent(d.onMove(book(3, "Abertura do Cavalo do Rei")), P6, Intent.NAME_OPENING)
        assertNull(d.onMove(book(4, "Abertura do Cavalo do Rei")))
        val ruy = d.onMove(book(5, "Ruy Lopez: Defesa Morphy"))
        assertEvent(ruy, P6, Intent.NAME_OPENING)
        assertEquals("Ruy Lopez: Defesa Morphy", ruy?.focus?.detail)
        assertNull(d.onMove(book(7, "Ruy Lopez: Defesa Morphy, Fechada")))
    }

    @Test fun ac_tut_06_sicilianAndFrenchAreNamedWhenEnteredNotBefore() {
        val sicilian = director()
        val opening = read(phase = CoachPhase.OPENING)
        fun book(ply: Int, name: String) = mv(ply, Concept.BOOK_OPENING, details = mapOf(Concept.BOOK_OPENING to name), read = opening)
        assertEvent(sicilian.onMove(book(3, "Defesa Siciliana")), P6, Intent.NAME_OPENING)
        assertNull(sicilian.onMove(book(5, "Defesa Siciliana: Najdorf")))
        val french = director()
        assertEvent(french.onMove(book(3, "Defesa Francesa")), P6, Intent.NAME_OPENING)
        assertNull(french.onMove(book(5, "Defesa Francesa: Winawer")))
    }

    @Test fun p7NeedsTwoMovesOutOfTheBookInARow() {
        // O livro do app pode pular um lance e voltar (1...d5 fora, 2...Dxd5 dentro): um lance fora do livro ainda não é "saiu".
        val d = director()
        val opening = read(phase = CoachPhase.OPENING)
        d.onMove(mv(1, quality = MoveQuality.BOOK, read = opening))
        assertNotEvent(d.onMove(mv(2, read = opening)), P7)
        assertNotEvent(d.onMove(mv(3, quality = MoveQuality.BOOK, read = opening)), P7)
    }

    @Test fun p7LeavingTheBookSpeaksOnce() {
        val d = director()
        val opening = read(phase = CoachPhase.OPENING)
        d.onMove(mv(1, Concept.BOOK_OPENING, details = mapOf(Concept.BOOK_OPENING to "Defesa Italiana"), read = opening))
        assertNull(d.onMove(mv(8, read = opening)))
        assertEvent(d.onMove(mv(9, read = opening)), P7, Intent.OUT_OF_BOOK, 45)
        assertNull(d.onMove(mv(13, read = opening)))
    }

    // AC-TUT-06 (#740): P7 é classe L como o P6; uma fala 3 plies antes (aqui o nome da família) não pode engolir o "saiu do livro".
    @Test fun ac_tut_06_p7LeavingTheBookIsNotSwallowedByASpeechThreePliesEarlier() {
        val d = director()
        val opening = read(phase = CoachPhase.OPENING)
        assertEvent(d.onMove(mv(5, Concept.BOOK_OPENING, details = mapOf(Concept.BOOK_OPENING to "Abertura Italiana"), read = opening)), P6, Intent.NAME_OPENING)
        assertNull(d.onMove(mv(6, read = opening)))
        assertEvent(d.onMove(mv(7, read = opening)), P7, Intent.OUT_OF_BOOK, 45)
    }

    // ---------- F1..F6 estado ----------

    @Test fun f1PhaseChangeSpeaksOncePerPhase() {
        val d = director()
        assertNull(d.onMove(mv(1, read = read(phase = CoachPhase.OPENING))))
        val spec = d.onMove(mv(17, read = read(phase = CoachPhase.MIDDLEGAME)))
        assertEvent(spec, F1, Intent.PHASE_CHANGE, 50)
        assertEquals("MIDDLEGAME", spec?.detail)
        assertNull(d.onMove(mv(25, read = read(phase = CoachPhase.MIDDLEGAME))))
        assertEquals("ENDGAME", d.onMove(mv(61, read = read(phase = CoachPhase.ENDGAME)))?.detail)
    }

    @Test fun f2CrossingSeventyAnnouncesAndHysteresisHoldsIt() {
        val d = director()
        assertNull(d.onMove(mv(1, read = read(win = 65.0))))
        val up = d.onMove(mv(3, read = read(win = 72.0)))
        assertEvent(up, F2, Intent.GAME_STATE, 55)
        assertEquals("better", up?.detail)
        assertNull(d.onMove(mv(5, read = read(win = 68.0))))
        assertNotEvent(d.onMove(mv(23, read = read(win = 74.0))), F2)
        d.onMove(mv(25, read = read(win = 50.0)))
        assertEvent(d.onMove(mv(45, read = read(win = 75.0))), F2)
    }

    @Test fun f2CrossingThirtyAnnouncesAWorsePosition() {
        val spec = director().onMove(mv(3, read = read(win = 28.0)))
        assertEvent(spec, F2, priority = 55)
        assertEquals("worse", spec?.detail)
    }

    @Test fun f2LostPositionRepeatsEvery22PliesWithPriority50() {
        val d = director()
        assertEvent(d.onMove(mv(1, read = read(win = 12.0))), F2)
        assertNull(d.onMove(mv(5, read = read(win = 12.0))))
        assertEvent(d.onMove(mv(25, read = read(win = 12.0))), F2, priority = 50)
    }

    @Test fun f3TurnaroundWithin2PliesSpeaksWithPriority78() {
        val d = director()
        d.onMove(mv(1, read = read(win = 35.0)))
        d.onMove(mv(2, read = read(win = 36.0)))
        assertEvent(d.onMove(mv(3, read = read(win = 62.0))), F3, Intent.TURNAROUND, 78)
    }

    @Test fun f3CooldownOfEightPliesKeepsTheSecondTurnaroundSilent() {
        // Virada boa no ply 3 e virada ruim no ply 5 (2 plies depois: o mínimo da classe B já passou); só o cooldown de 8 do F3 segura a segunda.
        val d = director()
        d.onMove(mv(1, read = read(win = 35.0)))
        d.onMove(mv(2, read = read(win = 36.0)))
        assertEvent(d.onMove(mv(3, read = read(win = 62.0))), F3)
        d.onMove(mv(4, read = read(win = 61.0)))
        assertNull(d.onMove(mv(5, read = read(win = 38.0))), "2ª virada dentro de 8 plies")
        d.onMove(mv(9, read = read(win = 37.0)))
        d.onMove(mv(10, read = read(win = 37.0)))
        assertEvent(d.onMove(mv(11, read = read(win = 63.0))), F3)
    }

    @Test fun f3IsSilentWhenASpecificEventSpokeOnTheSameMove() {
        val d = director()
        d.onMove(mv(1, read = read(win = 35.0)))
        d.onMove(mv(2, read = read(win = 36.0)))
        assertEvent(d.onMove(mv(3, Concept.FORK, read = read(win = 62.0, swing = 26.0))), T1)
    }

    @Test fun f4SeesawSpeaksOncePerGame() {
        val d = director()
        assertEvent(d.onMove(mv(1, read = read(flips = 3))), F4, Intent.SEESAW, 45)
        assertNotEvent(d.onMove(mv(21, read = read(flips = 4))), F4)
    }

    @Test fun f5ConvertSpeaksWithPriority50() {
        val d = director()
        val won = read(win = 93.0)
        d.onMove(mv(1, read = won)) // F2 (cruzou 70) fala aqui
        val events = (2..12).mapNotNull { d.onMove(mv(it, read = won))?.takeIf { s -> s.event == F5 } }
        assertEquals(1, events.size)
        assertEquals(Intent.CONVERT, events.single().intent)
        assertEquals(50, events.single().priority)
    }

    @Test fun f6PhaseTipOnlyAfter14PliesOfSilence() {
        val d = director()
        d.onMove(mv(1, Concept.FORK)) // fala
        for (ply in 2..14) assertNull(d.onMove(mv(ply)), "ply $ply")
        val tip = d.onMove(mv(15))
        assertEvent(tip, F6, Intent.PHASE_TIP, 20)
        assertEquals("MIDDLEGAME", tip?.detail)
    }

    @Test fun f6NotWhenTheChanceIsExtreme() {
        val d = director()
        d.onMove(mv(1, Concept.FORK))
        for (ply in 2..20) assertNull(d.onMove(mv(ply, read = read(win = 10.0))).takeIf { it?.event == F6 })
    }

    // ---------- G1 fim ----------

    @Test fun g1GameOverCarriesTheEventAndPriority90() {
        val spec = director().onGameOver(1.0, "mate")
        assertEquals(G1, spec.event)
        assertEquals(90, spec.priority)
    }

    // ---------- Arbitragem ----------

    @Test fun highestPriorityWinsAmongCandidates() {
        // Tática executada (80) e plano (55) no mesmo lance: fala a tática.
        assertEvent(director().onMove(mv(1, Concept.FORK, Concept.ROOK_OPEN_FILE)), T1)
    }

    @Test fun classCWaitsTheWindowScaledByFrequency() {
        fun gap(f: CoachFrequency): Int {
            val d = director(f)
            assertNotNull(d.onMove(mv(1, Concept.ROOK_OPEN_FILE)))
            var ply = 2
            while (d.onMove(mv(ply, Concept.KNIGHT_OUTPOST)) == null) ply++
            return ply - 1
        }
        assertEquals(8, gap(CoachFrequency.FEW))
        assertEquals(4, gap(CoachFrequency.NORMAL))
        assertEquals(2, gap(CoachFrequency.MANY))
    }

    @Test fun classBNeedsTwoPliesSinceTheLastSpeech() {
        val d = director()
        assertEvent(d.onMove(mv(1, Concept.FORK)), T1)
        assertNull(d.onMove(mv(2, Concept.SKEWER)).takeIf { it?.event == T1 })
        assertEvent(d.onMove(mv(3, Concept.SKEWER)), T1)
    }

    @Test fun classBHasAtMostThreeSpeechesInTwelvePlies() {
        val d = director()
        assertEvent(d.onMove(mv(1, Concept.FORK)), T1)
        assertEvent(d.onMove(mv(3, Concept.SKEWER)), T1)
        assertEvent(d.onMove(mv(5, Concept.PIN, details = mapOf(Concept.PIN to "absoluta"))), T1)
        assertNull(d.onMove(mv(7, Concept.DISCOVERED_ATTACK)), "4º evento B em 12 plies")
        assertEvent(d.onMove(mv(13, Concept.DISCOVERED_ATTACK)), T1)
    }

    @Test fun nothingSpeaksOnAQuietMove() {
        assertNull(director().onMove(mv(1)))
        assertNull(director().onMove(mv(2)))
    }

    @Test fun lostPositionStillGetsRoutineSpeechButNoPraise() {
        // A simulação da seção 8 comenta plano, troca e fase mesmo com o jogador a 8% (partida B); só o elogio de lance neutro some.
        assertEvent(director().onMove(mv(1, Concept.ROOK_OPEN_FILE, read = read(win = 5.0, swing = 0.0))), P1)
        assertNotEvent(director().onMove(mv(1, Concept.FORK, read = read(win = 5.0, swing = 0.0))), T1)
    }

    @Test fun neverModeKeepsOnlyAlertsAndSevereErrors() {
        val d = director(mode = TeachMode.NEVER)
        assertNull(d.onMove(mv(1, Concept.FORK)))
        assertNull(d.onMove(mv(3, Concept.ROOK_OPEN_FILE)))
    }

    @Test fun blundersModeKeepsClassAAndTheThreatAlert() {
        val d = director(mode = TeachMode.BLUNDERS)
        assertNull(d.onMove(mv(1, Concept.FORK)))
        assertEvent(d.onMove(mv(2, read = read(threat = threat()))), A2)
    }

    @Test fun withoutAReadTheDirectorStillCommentsOnWhatTheMoveShows() {
        // Sem análise do motor não há leitura: nada de chance, mas a tática do lance ainda se explica.
        assertEvent(director().onMove(mv(1, Concept.FORK, read = null)), T1)
    }

    @Test fun reachesTheContractTheFacadeUses() {
        val d = director()
        d.setMemory(app.chesstier.memory.CoachMemory())
        d.opinions = true
        assertEquals(CoachFrequency.NORMAL, d.effectiveFrequency)
        assertNotNull(d.onGameStart(resumed = false))
        assertTrue(d.onTakeback(0).intent == Intent.TAKEBACK)
        d.reset()
    }
}

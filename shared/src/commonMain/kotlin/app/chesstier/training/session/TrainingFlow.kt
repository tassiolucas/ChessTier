package app.chesstier.training.session

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.academy.mastery.TrainingResult
import app.chesstier.training.learn.PlanQuiz
import app.chesstier.training.learn.WhyLine
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.TrainingCard
import app.chesstier.training.pack.TrainingCards
import app.chesstier.training.pack.TrainingPack

/** Arrow on the training board: the line's move is [RIGHT] (green), the move the student played is [WRONG] (red). */
enum class TrainingArrowKind { RIGHT, WRONG }
data class TrainingArrow(val from: String, val to: String, val kind: TrainingArrowKind)

/** Run phases as the student sees them: GUIDED = "Guiado", ALONE = "Sozinho" (the first run alone and the repeat). */
enum class RunPhase { GUIDED, ALONE }

/** The quick "qual o plano?" question (AC-ACA-22): [chosen] is null while it waits; [options] and [correct] stay so the screen can show the right plan beside the pick. */
data class QuizState(val options: List<String>, val correct: Int, val chosen: Int? = null) {
    val open: Boolean get() = chosen == null
    val right: Boolean get() = chosen == correct
}

/**
 * What the student learned from the move just played (AC-ACA-21): the why in one [line]; plan, reply and tags stay behind "ver mais"
 * ([hasMore]) and the plan opens by itself once the quiz was answered ([planRevealed]).
 */
data class Learned(val why: MoveWhy, val quiz: QuizState? = null) {
    val line: WhyLine get() = WhyLine.of(why.why)
    val planRevealed: Boolean get() = quiz?.open == false
    val hasMore: Boolean get() = line.truncated || !why.plan.isNullOrBlank() || !why.reply.isNullOrBlank() || why.tags.isNotEmpty()
}

/** Back of a card: the move, why, plan and the answer, shown after a miss or a request for help; the student still plays the move. */
data class CardBack(val fen: String, val moveNumber: Int, val white: Boolean, val why: MoveWhy, val arrow: Pair<String, String>)

/** What the training screen shows now. The screen only draws it; every decision lives in [TrainingFlow]. */
sealed interface TrainingView {
    data class Intro(
        val fen: String, val why: String?, val plan: String?, val tags: List<String>, val moves: Int, val minutes: Int,
    ) : TrainingView

    /** A move of the line, guided or alone. [mistake] is set after a wrong move; [why] after help; [learned] after the right move (AC-ACA-21). */
    data class Run(
        val phase: RunPhase, val step: Int, val total: Int, val fen: String,
        val arrows: List<TrainingArrow>, val why: MoveWhy?, val mistake: MoveDifference?,
        val learned: Learned? = null,
        /** After a mistake: the position with the wrong move played, so the board shows it and "Jogar de novo" slides it back (#589). */
        val played: String? = null,
    ) : TrainingView

    /** A position that caught the student before ("Os difíceis"). [hint] is the concept tag once "Ver dica" was tapped. */
    data class Hardest(
        val position: Int, val total: Int, val fen: String, val hint: String?,
        val arrows: List<TrainingArrow>, val why: MoveWhy?, val mistake: MoveDifference?,
        /** After a mistake: the position with the wrong move played, so the board shows it and "Jogar de novo" slides it back (#589). */
        val played: String? = null,
    ) : TrainingView

    /** A card of the pile; [back] is set once it was missed or help was asked. */
    data class Card(
        val counts: Map<PileSlot, Int>, val moveNumber: Int, val white: Boolean, val fen: String, val back: CardBack?,
        /** Cards waiting behind this one: the main pile draws [PileLayers.of] layers for it. */
        val behind: Int = 0,
        /** The next cards of the pile (up to [UPCOMING_MAX]) with their positions, drawn under this one. */
        val upcoming: List<UpcomingCard> = emptyList(),
    ) : TrainingView

    /** The board moving on its own before the next instruction (#486): [settle] frames one after the other; [Settle.completed] says "Fase concluída". */
    data class Settling(
        val settle: Settle, val next: String,
        /** Piles after the move (a card leaving already counts in its new pile) and the cards still queued behind the table. */
        val counts: Map<PileSlot, Int> = emptyMap(), val queued: Int = 0,
        /** The cards that come up once the leaving one is gone (already counted in [queued]): the next on top, then the following. */
        val upcoming: List<UpcomingCard> = emptyList(),
    ) : TrainingView {
        /** The next picture is not one move away (new line, phase or card): the board fades to it instead of cutting. */
        val fadesToNext: Boolean get() = next != settle.lastFen
    }

    /** End. [cards] are the cards that went into the pile this session; [hardOnes] the moves that caught the student. */
    data class Done(val moves: Int, val cards: Int, val hardOnes: Int, val errors: Int) : TrainingView
}

/**
 * Presenter of the training screen (#456): turns the plain mutable [TrainingSession] into [TrainingView]s and keeps the
 * little UI state the engine does not own (the mistake on the table, a revealed move, the card back, the hint).
 * Call [view] after every action; the screen reads it again with its own tick counter.
 */
class TrainingFlow(
    private val pack: TrainingPack,
    private val session: TrainingSession,
    /** Called with the position and the line's move (UCI) each time the student plays a wrong move (#569). */
    private val onMistake: (fen: String, expectedUci: String) -> Unit = { _, _ -> },
    /** Called once with true/false when the student answers the plan quiz (XP is paid on true); not on a replay (AC-ACA-22). */
    private val onQuiz: (right: Boolean) -> Unit = { _ -> },
) {
    private var mistake: TrainingAnswer.Wrong? = null
    private val actions = mutableListOf<String>()
    private var replaying = false

    /** A mistake that was on the table when [restore] ran: the screen keeps it until the student acts instead of retrying by itself (#609). */
    var mistakeHeld = false
        private set
    private var revealed = false
    private var hintShown = false
    private var cardBack: CardBack? = null
    private var learned: MoveWhy? = null
    private var quiz: PlanQuiz? = null
    private var quizChosen: Int? = null
    private var quizAsked = false
    private val quizPool: List<String> by lazy { PlanQuiz.poolOf(pack, session.lineId) }
    private val cardsByFen: Map<String, TrainingCard> =
        TrainingCards.of(pack).groupBy { it.fen }.mapValues { it.value.first() }

    private val settles = ArrayDeque<Settle>()
    /** The board sequence being played now, null when the board is at rest. */
    val settling: Settle? get() = settles.firstOrNull()

    /** The screen finished playing [settling]; whatever comes next is shown. */
    fun settled() { actions += "z"; settles.removeFirstOrNull() }

    /**
     * The student's actions so far, as one string that survives a configuration change (#609). The session is deterministic,
     * so [restore] on a fresh flow of the same pack replays them and lands on the same stage, piles, mistake and card.
     */
    val saved: String get() = actions.joinToString(",")

    /** Replays [saved] (from an earlier flow of the same pack); mistakes are not logged again. Unreadable input leaves what was replayed up to there. */
    fun restore(saved: String) {
        replaying = true
        try {
            saved.split(',').filter { it.isNotEmpty() }.forEach { step ->
                when {
                    step == "s" -> start()
                    step == "z" -> settled()
                    step == "h" -> askForHelp()
                    step == "t" -> tryAgain()
                    step == "i" -> showHint()
                    step == "c" -> claimCompletion()
                    step.startsWith("q") -> step.drop(1).toIntOrNull()?.let { answerQuiz(it) }
                    step.startsWith("p") && step.length >= 5 ->
                        play(step.substring(1, 3), step.substring(3, 5), step.getOrNull(5))
                }
            }
        } finally { replaying = false }
        mistakeHeld = mistake != null
    }

    private fun collectSettles() { settles += session.drainSettles() }

    val stage: TrainingStage get() = session.stage
    val phase: PackPhase get() = pack.phase
    val title: String get() = pack.title
    /** Line under the title when the caller has none of its own (themes): the pack's first plan sentence. */
    val subtitle: String get() = TrainingHeading.subtitle(pack)
    val fen: String get() = session.fen
    /** True when the board takes a move now (not on the intro or the end); a revealed card still waits for the student's move. */
    val acceptsMoves: Boolean
        get() = settles.isEmpty() && session.stage != TrainingStage.INTRO && session.stage != TrainingStage.DONE

    /** The student plays the side the pack teaches. */
    val studentWhite: Boolean get() = pack.side == app.chesstier.training.pack.PackSide.WHITE

    fun canPick(square: String): Boolean {
        if (!acceptsMoves) return false
        val game = ChessGame.fromFen(session.fen)
        return game.pieceAt(square)?.isUpperCase() == (game.sideToMove == 'w')
    }

    fun targets(from: String): Set<String> =
        if (acceptsMoves) ChessGame.fromFen(session.fen).legalMoves().filter { it.from == from }.map { it.to }.toSet() else emptySet()

    fun start() = session.acknowledgeIntro().also { actions += "s"; clear(); collectSettles() }

    /**
     * The student moved [from]→[to]. Returns the engine's answer so the screen can react (haptics, sound).
     * A pawn reaching the last rank with no [promotion] becomes a queen, as in the other Academy screens (#557).
     */
    /** Right answers in a row in this training (AC-TRE-26). */
    var combo: app.chesstier.stars.Combo = app.chesstier.stars.Combo()
        private set

    fun play(from: String, to: String, promotion: Char? = null): TrainingAnswer {
        if (!acceptsMoves) return TrainingAnswer.NotNow
        actions += "p$from$to${promotion ?: ""}"
        mistakeHeld = false
        val before = session.fen
        val promotion = promotion ?: ChessGame.fromFen(before).promotionChoices(from, to).firstOrNull { it.lowercaseChar() == 'q' }
        val onCard = session.stage == TrainingStage.PILE
        val expected = session.lineMove
        val stageBefore = session.stage
        return session.play(Move(from, to, promotion)).also { answer ->
            when (answer) {
                is TrainingAnswer.Right -> {
                    combo = combo.hit(); clear(); collectSettles()
                    if (session.stage == stageBefore && stageBefore in RUNS) { learned = answer.why; askQuizOnce(answer.why, stageBefore) }
                }
                is TrainingAnswer.Wrong -> {
                    learned = null; quiz = null; quizChosen = null
                    combo = combo.miss()
                    mistake = answer
                    if (!replaying) expected?.let { onMistake(before, it.uci()) }
                    if (onCard && expected != null) cardBack = backOf(before, expected.from to expected.to)
                }
                else -> Unit
            }
        }
    }

    /** The first guided move of the chapter that has a plan and two other plans to confuse it with asks the quiz (AC-ACA-22). */
    private fun askQuizOnce(why: MoveWhy, stage: TrainingStage) {
        if (quizAsked || stage != TrainingStage.GUIDED) return
        val right = PlanQuiz.label(why.plan, why.tags) ?: return
        quiz = PlanQuiz.of(right, quizPool, seed = why.san.hashCode() xor session.fen.hashCode()) ?: return
        quizAsked = true
    }

    private val quizOpen: PlanQuiz? get() = learned?.let { quiz?.takeIf { quizChosen == null } }

    /** The student picked option [choice] of the open quiz: the combo moves, XP is paid on a right one. False when there is no open quiz or the pick was wrong. */
    fun answerQuiz(choice: Int): Boolean {
        val q = quizOpen ?: return false
        if (choice !in q.options.indices) return false
        actions += "q$choice"
        quizChosen = choice
        val right = choice == q.correct
        combo = if (right) combo.hit() else combo.miss()
        if (!replaying) onQuiz(right)
        return right
    }

    /** "Pedir ajuda" (or "Ver o lance" after a mistake): shows the line's move and why; on a card, turns it over. */
    fun askForHelp() {
        actions += "h"
        mistakeHeld = false
        learned = null
        val before = session.fen
        val onCard = session.stage == TrainingStage.PILE
        val expected = session.lineMove
        session.askForHelp()
        mistake = null
        if (onCard && expected != null) cardBack = backOf(before, expected.from to expected.to) else revealed = true
    }

    /** "Jogar de novo": clears the mistake so the student tries the same position again. */
    fun tryAgain() { actions += "t"; mistakeHeld = false; mistake = null; revealed = false; learned = null }

    /** "Ver dica" on a hard position. */
    fun showHint() { actions += "i"; hintShown = true }

    /** True exactly once at the end: credit the Elo and the review on that single true. */
    fun claimCompletion(): Boolean = session.claimCompletion().also { if (it) actions += "c" }

    val unaidedErrors: Int get() = session.unaidedErrors
    /** Stars of the run (AC-ACA-23): the lesson rule over the help asked and the mistakes made without help. */
    val stars: Int get() = result.stars

    /** The training so far as the stars and the medal of the Academy read it (AC-ACA-26): same help count and mistakes as [stars]. */
    val result: TrainingResult
        get() = TrainingResult(errors = session.unaidedErrors, helps = actions.count { it == "h" }, bestCombo = combo.best)
    val cardsInPlay: Int get() = session.cardsInPlay

    fun view(): TrainingView = settling?.let { TrainingView.Settling(it, settles.getOrNull(1)?.frames?.first()?.fen ?: session.fen, session.pileCounts, session.cardsQueued, session.upcoming(skipTable = false)) } ?: when (session.stage) {
        TrainingStage.INTRO -> intro()
        TrainingStage.GUIDED -> run(RunPhase.GUIDED)
        TrainingStage.ALONE, TrainingStage.REPEAT -> run(RunPhase.ALONE)
        TrainingStage.HARDEST -> hardest()
        TrainingStage.PILE -> TrainingView.Card(
            session.pileCounts, moveNumberOf(session.fen), whiteToMove(session.fen), session.fen, cardBack, session.cardsBehind, session.upcoming(skipTable = true),
        )
        TrainingStage.DONE -> TrainingView.Done(session.progress.total.coerceAtLeast(totalMoves()), session.cardsInPlay, session.hardSans.size, session.unaidedErrors)
    }

    private fun totalMoves() = session.moveCount

    private fun intro(): TrainingView.Intro {
        val moves = totalMoves()
        val tags = (pack.lines.firstOrNull { it.id == session.lineId } ?: pack.lines.first()).moves.flatMap { it.tags }.distinct().take(INTRO_TAGS)
        return TrainingView.Intro(session.fen, session.intro?.why, session.intro?.plan, tags, moves, minutes = (moves / 2).coerceAtLeast(1))
    }

    private fun run(phase: RunPhase): TrainingView.Run {
        val p = session.progress
        val shown = mistake != null || revealed
        return TrainingView.Run(
            phase, step = (p.done + 1).coerceAtMost(p.total), total = p.total, fen = session.fen,
            // Play before reading (AC-ACA-21): the guided run draws the arrow; the why comes after the right move.
            arrows = arrows(shown || phase == RunPhase.GUIDED), why = session.currentWhy.takeIf { shown }, mistake = mistake?.difference,
            learned = learned?.let { Learned(it, quizState()) }, played = mistake?.playedFen?.takeIf { it.isNotEmpty() },
        )
    }

    private fun quizState(): QuizState? = quiz?.let { QuizState(it.options, it.correct, quizChosen) }

    private fun hardest(): TrainingView.Hardest {
        val p = session.progress
        val shown = mistake != null || revealed
        val hint = cardsByFen[session.fen]?.tags?.firstOrNull().takeIf { hintShown }
        return TrainingView.Hardest(
            position = (p.done + 1).coerceAtMost(p.total), total = p.total, fen = session.fen, hint = hint,
            arrows = arrows(shown), why = session.currentWhy.takeIf { shown }, mistake = mistake?.difference, played = mistake?.playedFen?.takeIf { it.isNotEmpty() },
        )
    }

    private fun arrows(showLine: Boolean): List<TrainingArrow> {
        val wrong = mistake
        return when {
            wrong != null -> listOf(
                TrainingArrow(wrong.playedArrow.first, wrong.playedArrow.second, TrainingArrowKind.WRONG),
                TrainingArrow(wrong.expectedArrow.first, wrong.expectedArrow.second, TrainingArrowKind.RIGHT),
            )
            showLine -> session.lineMove?.let { listOf(TrainingArrow(it.from, it.to, TrainingArrowKind.RIGHT)) }.orEmpty()
            else -> emptyList()
        }
    }

    private fun backOf(fen: String, arrow: Pair<String, String>): CardBack {
        val card = cardsByFen[fen]
        val why = card?.let { MoveWhy(it.answerSan, it.why, it.plan, it.tags, it.reply) }
            ?: mistake?.difference?.let { MoveWhy(it.expectedSan, it.lineWhy, it.plan, emptyList(), null) }
            ?: MoveWhy("", "", null, emptyList(), null)
        return CardBack(fen, moveNumberOf(fen), whiteToMove(fen), why, arrow)
    }

    private fun clear() { learned = null; quiz = null; quizChosen = null; mistakeHeld = false; mistake = null; revealed = false; hintShown = false; cardBack = null }

    private fun whiteToMove(fen: String) = ChessGame.fromFen(fen).sideToMove == 'w'
    private fun moveNumberOf(fen: String) = fen.split(' ').getOrNull(5)?.toIntOrNull() ?: 1

    private companion object {
        const val INTRO_TAGS = 2
        val RUNS = setOf(TrainingStage.GUIDED, TrainingStage.ALONE, TrainingStage.REPEAT)
    }
}

/** The Elo bar of the end screen: how much of the 100-point band the Elo had ([before]) and how much the gain filled ([gain]). */
data class EloBar(val before: Float, val gain: Float) {
    companion object {
        private const val BAND = 100f
        fun of(eloBefore: Int, eloAfter: Int): EloBar {
            val start = (eloBefore % BAND.toInt()) / BAND
            return EloBar(start, ((eloAfter - eloBefore) / BAND).coerceIn(0f, 1f - start))
        }
    }
}

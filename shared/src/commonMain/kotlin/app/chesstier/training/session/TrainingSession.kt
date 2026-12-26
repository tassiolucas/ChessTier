package app.chesstier.training.session

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.RetryJudge
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.TrainingCards
import app.chesstier.training.learn.Chapter
import app.chesstier.training.pack.TrainingPack

/** Where the student is. Display steps: GUIDED = "Guiado", ALONE + REPEAT = "Sozinho", HARDEST = "Os difíceis", PILE = "O monte". */
enum class TrainingStage { INTRO, GUIDED, ALONE, HARDEST, REPEAT, PILE, DONE }

/** Spaced-repetition piles: "No monte", "Voltam logo", "Na cabeça". */
enum class PileSlot { IN_PILE, COMING_BACK, IN_HEAD }

/** The idea behind a move of the line (text is pt-BR, from the pack). */
data class MoveWhy(val san: String, val why: String, val plan: String?, val tags: List<String>, val reply: String?)

/** What separates the played move from the line's: shown on a mistake (the line's why, and the engine fact from [RetryJudge]). */
data class MoveDifference(val playedSan: String, val expectedSan: String, val lineWhy: String, val plan: String?, val betterBecause: String?)

sealed interface TrainingAnswer {
    /** [opponentReply] is the line's answer in English SAN, null when none or when a card/hard position is answered. */
    data class Right(val san: String, val why: MoveWhy, val opponentReply: String?) : TrainingAnswer
    data class Wrong(val difference: MoveDifference, val playedArrow: Pair<String, String>, val expectedArrow: Pair<String, String>, val playedFen: String = "") : TrainingAnswer
    /** Not a legal move here: nothing changed. */
    data object Illegal : TrainingAnswer
    /** No move is expected now (intro or end). */
    data object NotNow : TrainingAnswer
}

data class TrainingProgress(val done: Int, val total: Int)

/** [answers] and [whys] are parallel: the first is the line's main answer; [why] is the main answer's. */
/** A card of the pile waiting under the top one: its real position, drawn before it is needed (#520). */
data class UpcomingCard(val fen: String)

const val UPCOMING_MAX = 2

private class Challenge(val key: String, val fen: String, val answers: List<Move>, val whys: List<MoveWhy>) {
    val why: MoveWhy get() = whys.first()
    /** The why of the answer played (the main one's when [move] is not an answer). */
    fun whyOf(move: Move): MoveWhy = whys.getOrElse(answers.indexOf(move)) { why }
}

/** A student move of the line: [precedingOpponent] was played just before it, [replySan] is the answer after it. */
private class Step(val challenge: Challenge, val precedingOpponent: Move?, val replySan: String?, val fenBeforeOpponent: String?)

/**
 * Training session over a [TrainingPack] (schema v1), one line at a time: intro, guided ("Guiado"), alone, the hard
 * ones, repeat and the spaced pile of cards, then done. Same engine for openings, middlegame themes and endgame technique:
 * the line starts from its `startFen` (null = standard start). Plain mutable state: the screen reads it after each call.
 * A mistake never ends the session: it is counted in [unaidedErrors] (not while guided) and explained by [TrainingAnswer.Wrong].
 */
class TrainingSession private constructor(
    /** The why of the line being trained: the pack's for its first line, the line's own for a variant (null when it has none). */
    val intro: PackIntro?,
    private val steps: List<Step>,
    private val cards: List<Challenge>,
    private val slots: MutableMap<String, PileSlot>,
    /** The line's own start position, before any move: the intro shows it and a line of the other side plays its first move from it. */
    val lineStartFen: String,
    /** Id of the pack line this session trains (the first one unless a `lineId` was asked). */
    val lineId: String,
) {
    /** How many of the student's moves this session trains (the whole line, or one chapter of it). */
    val moveCount: Int get() = steps.size

    var stage = TrainingStage.INTRO
        private set
    var unaidedErrors = 0
        private set
    /** The opponent move just before the current position (to draw it), when the line has one. */
    var lastOpponentMove: Pair<String, String>? = null
        private set

    private var index = 0
    private var runDirty = false
    private var hintShown = false
    private val hard = linkedSetOf<Int>()
    private var queue = ArrayDeque<Int>()
    private var queueTotal = 0
    /** The card on the table was missed or revealed: it still waits for the right move, then comes back soon (#489). */
    private var cardMissed = false
    private var completionClaimed = false
    private val settles = ArrayDeque<Settle>()

    /** The board sequences produced since the last call, in order (the screen plays them before showing the next instruction). */
    fun drainSettles(): List<Settle> = settles.toList().also { settles.clear() }

    private val current: Challenge?
        get() = when (stage) {
            TrainingStage.GUIDED, TrainingStage.ALONE, TrainingStage.REPEAT -> steps.getOrNull(index)?.challenge
            TrainingStage.HARDEST -> queue.firstOrNull()?.let { steps[it].challenge }
            TrainingStage.PILE -> queue.firstOrNull()?.let { cards[it] }
            else -> null
        }

    val fen: String get() = current?.fen ?: lineStartFen
    /** The move the line plays now: what the arrow points at and what a card expects. */
    val lineMove: Move? get() = current?.answers?.first()
    val hintArrow: Pair<String, String>?
        get() = lineMove?.takeIf { stage != TrainingStage.PILE && (stage == TrainingStage.GUIDED || hintShown) }?.let { it.from to it.to }
    /** The why of the expected move: always while guided, after help or a mistake elsewhere; never on a card. */
    val currentWhy: MoveWhy? get() = current?.why?.takeIf { stage != TrainingStage.PILE && (stage == TrainingStage.GUIDED || hintShown) }
    val hardSans: List<String> get() = hard.sorted().map { steps[it].challenge.why.san }
    /** The pile of the card on the table; null outside the pile. */
    val currentSlot: PileSlot? get() = if (stage == TrainingStage.PILE) queue.firstOrNull()?.let { slots.getValue(cards[it].key) } else null
    /** Cards waiting behind the one on the table (the pile's own stack); 0 outside the pile. */
    val cardsBehind: Int get() = if (stage == TrainingStage.PILE) (queue.size - 1).coerceAtLeast(0) else 0
    /** Pile of the card that just left (the next one is not on the table yet): what is still queued. */
    val cardsQueued: Int get() = if (stage == TrainingStage.PILE) queue.size else 0
    /** The cards under the one on the table (when [skipTable]) or the next ones to come (after a card left), loaded ahead: at most [UPCOMING_MAX]. */
    fun upcoming(skipTable: Boolean): List<UpcomingCard> =
        if (stage != TrainingStage.PILE) emptyList()
        else queue.drop(if (skipTable) 1 else 0).take(UPCOMING_MAX).map { UpcomingCard(cards[it].fen) }
    val pileCounts: Map<PileSlot, Int> get() = PileSlot.entries.associateWith { s -> slots.values.count { it == s } }
    /** Cards that had to reach "Na cabeça" when the pile began (those already there from before are not counted). */
    var cardsInPlay = 0
        private set
    val progress: TrainingProgress
        get() = when (stage) {
            TrainingStage.HARDEST -> TrainingProgress(queueTotal - queue.size, queueTotal)
            TrainingStage.PILE -> TrainingProgress(pileCounts.getValue(PileSlot.IN_HEAD), cards.size)
            else -> TrainingProgress(index.coerceAtMost(steps.size), steps.size)
        }

    /** Intro acknowledged: leaves the intro for the guided run. */
    fun acknowledgeIntro() {
        if (stage == TrainingStage.INTRO) startRun(TrainingStage.GUIDED)
    }

    /** True exactly once, when the session is done: the caller credits the Elo and the review on that single true. */
    fun claimCompletion(): Boolean {
        if (stage != TrainingStage.DONE || completionClaimed) return false
        completionClaimed = true
        return true
    }

    /** "Pedir ajuda": shows the arrow and why (runs) or reveals the card, which then comes back soon; nothing is played for the student. */
    fun askForHelp(): MoveWhy? {
        val c = current ?: return null
        when (stage) {
            TrainingStage.ALONE -> { hard += index; hintShown = true }
            TrainingStage.REPEAT -> { runDirty = true; hintShown = true }
            TrainingStage.HARDEST -> hintShown = true
            TrainingStage.PILE -> missCard()
            else -> Unit
        }
        return c.why
    }

    fun play(move: Move): TrainingAnswer {
        val c = current ?: return TrainingAnswer.NotNow
        val game = ChessGame.fromFen(c.fen)
        if (!game.isLegal(move)) return TrainingAnswer.Illegal
        if (move in c.answers) return right(c, c.whyOf(move), move)
        return wrong(c, game, move)
    }

    private fun right(c: Challenge, why: MoveWhy, played: Move): TrainingAnswer.Right {
        hintShown = false
        val before = stage
        val studentFen = ChessGame.fromFen(c.fen).also { it.applyMove(played) }.fen()
        val replySan = if (stage == TrainingStage.GUIDED || stage == TrainingStage.ALONE || stage == TrainingStage.REPEAT) steps[index].replySan else null
        var reply: String? = null
        var exit: CardExit? = null
        when (stage) {
            TrainingStage.HARDEST -> { queue.removeFirst(); if (queue.isEmpty()) startRun(TrainingStage.REPEAT) }
            TrainingStage.PILE -> {
                val i = queue.removeFirst()
                exit = if (cardMissed) CardExit.SENT_BACK else CardExit.SOLVED
                if (cardMissed) sendBack(i) else slots[cards[i].key] = PileSlot.IN_HEAD
                cardMissed = false
                if (queue.isEmpty()) stage = TrainingStage.DONE
            }
            else -> { reply = steps[index].replySan; advance() }
        }
        settles += settleOf(c.fen, played, studentFen, replySan, completed = stage != before, exit = exit)
        return TrainingAnswer.Right(why.san, why, reply)
    }

    private fun wrong(c: Challenge, game: ChessGame, move: Move): TrainingAnswer.Wrong {
        val expected = c.answers.first()
        val better = RetryJudge.forLine(c.fen, expected.uci())?.whyBetter(move.uci())
        val difference = MoveDifference(game.san(move), c.why.san, c.why.why, c.why.plan, better)
        if (stage != TrainingStage.GUIDED && stage != TrainingStage.PILE) unaidedErrors++ // a card counts its miss once, in missCard
        hintShown = true
        when (stage) {
            TrainingStage.ALONE -> hard += index
            TrainingStage.REPEAT -> runDirty = true
            TrainingStage.PILE -> missCard()
            else -> Unit // hardest and runs: the position stays until the student plays the line's move
        }
        val playedFen = ChessGame.fromFen(c.fen).also { it.applyMove(move) }.fen()
        return TrainingAnswer.Wrong(difference, move.from to move.to, expected.from to expected.to, playedFen)
    }

    /** A miss or a request for help on the card: it goes to "Voltam logo" now, but stays on the table until the line's move is played. */
    private fun missCard() {
        if (!cardMissed) { cardMissed = true; unaidedErrors++ }
        slots[cards[queue.first()].key] = PileSlot.COMING_BACK
    }

    private fun sendBack(card: Int) {
        slots[cards[card].key] = PileSlot.COMING_BACK
        queue.add(minOf(COMES_BACK_AFTER, queue.size), card)
        hintShown = false
    }

    private fun advance() {
        index++
        if (index < steps.size) { lastOpponentMove = steps[index].precedingOpponent?.let { it.from to it.to }; return }
        when (stage) {
            TrainingStage.GUIDED -> startRun(TrainingStage.ALONE)
            TrainingStage.ALONE -> if (hard.isEmpty()) startRun(TrainingStage.REPEAT) else startHardest()
            TrainingStage.REPEAT -> if (runDirty) startRun(TrainingStage.REPEAT) else startPile()
            else -> Unit
        }
    }

    private fun settleOf(fenBefore: String, played: Move, studentFen: String, replySan: String?, completed: Boolean, exit: CardExit? = null): Settle {
        val reply = replySan?.let { san -> ChessGame.fromFen(studentFen).let { g -> g.parseMove(san)?.also { g.applyMove(it) }?.let { m -> m to g.fen() } } }
        val closing = when {
            completed -> SettleTiming.COMPLETED_MS
            stage == TrainingStage.GUIDED || stage == TrainingStage.ALONE || stage == TrainingStage.REPEAT -> SettleTiming.SETTLE_MS
            else -> SettleTiming.CARD_MS
        }
        val frames = if (reply == null) listOf(BoardFrame(studentFen, played.from to played.to, closing))
        else listOf(
            BoardFrame(studentFen, played.from to played.to, SettleTiming.BEFORE_REPLY_MS),
            BoardFrame(reply.second, reply.first.from to reply.first.to, closing),
        )
        return Settle(frames, completed, exit, from = fenBefore)
    }

    private fun startRun(next: TrainingStage) {
        stage = next
        index = 0
        runDirty = false
        hintShown = false
        lastOpponentMove = steps[0].precedingOpponent?.let { it.from to it.to }
        val first = steps[0]
        val opening = first.precedingOpponent
        if (opening != null && first.fenBeforeOpponent != null) settles += Settle(listOf(
            BoardFrame(first.fenBeforeOpponent, null, SettleTiming.LOOK_MS),
            BoardFrame(first.challenge.fen, opening.from to opening.to, SettleTiming.SETTLE_MS),
        ))
    }

    private fun startHardest() {
        stage = TrainingStage.HARDEST
        queue = ArrayDeque(hard.sorted())
        queueTotal = queue.size
        hintShown = false
    }

    private fun startPile() {
        stage = TrainingStage.PILE
        hintShown = false
        cardMissed = false
        queue = ArrayDeque(cards.indices.filter { slots.getValue(cards[it].key) != PileSlot.IN_HEAD })
        cardsInPlay = queue.size
        if (queue.isEmpty()) stage = TrainingStage.DONE
    }

    companion object {
        /** A card that was missed or asked about comes back after this many other cards. */
        const val COMES_BACK_AFTER = 2

        /**
         * Null when the pack cannot be trained: no such line, an illegal move, or a student move without its why.
         * [startSlots] carries the piles of a previous session, keyed by position (cards already "Na cabeça" are skipped).
         */
        fun of(pack: TrainingPack, lineId: String? = null, startSlots: Map<String, PileSlot> = emptyMap(), chapter: Chapter? = null): TrainingSession? =
            runCatching { build(pack, lineId, startSlots, chapter) }.getOrNull()

        private fun build(pack: TrainingPack, lineId: String?, startSlots: Map<String, PileSlot>, chapter: Chapter?): TrainingSession? {
            val line = (if (lineId == null) pack.lines.firstOrNull() else pack.lines.firstOrNull { it.id == lineId }) ?: return null
            val student = if (pack.side == PackSide.WHITE) 'w' else 'b'
            val game = ChessGame.fromFen(line.startFen ?: ChessGame.STARTING_FEN)
            val steps = mutableListOf<Step>()
            var opponent: Move? = null
            var opponentFen: String? = null
            val lineStart = game.fen()
            line.moves.forEachIndexed { i, m ->
                val move = checkNotNull(game.parseMove(m.san)) { "illegal ${m.san}" }
                if (game.sideToMove == student) {
                    val why = MoveWhy(m.san, checkNotNull(m.why), m.plan, m.tags, m.reply)
                    val reply = line.moves.getOrNull(i + 1)?.san
                    steps += Step(Challenge(game.positionKey(), game.fen(), listOf(move), listOf(why)), opponent, reply, opponentFen)
                    opponent = null
                } else { opponent = move; opponentFen = game.fen() }
                check(game.applyMove(move))
            }
            if (steps.isEmpty()) return null
            // A chapter trains a slice of the student's moves (AC-ACA-23), starting where its first move is played.
            val trained = if (chapter == null) steps else steps.drop(chapter.from).take(chapter.count)
            if (trained.isEmpty()) return null
            val trainedKeys = trained.map { it.challenge.key }.toSet()
            val byPosition = LinkedHashMap<String, MutableList<app.chesstier.training.pack.TrainingCard>>()
            TrainingCards.of(pack).forEach { byPosition.getOrPut(ChessGame.fromFen(it.fen).positionKey()) { mutableListOf() } += it }
            val cards = byPosition.map { (key, group) ->
                val first = group.first()
                val g = ChessGame.fromFen(first.fen)
                val byMove = LinkedHashMap<Move, MoveWhy>()
                group.forEach { byMove.getOrPut(checkNotNull(g.parseMove(it.answerSan))) { MoveWhy(it.answerSan, it.why, it.plan, it.tags, it.reply) } }
                Challenge(key, first.fen, byMove.keys.toList(), byMove.values.toList())
            }
            val chosen = if (chapter == null) cards else cards.filter { it.key in trainedKeys }
            val slots = chosen.associate { it.key to (startSlots[it.key] ?: PileSlot.IN_PILE) }.toMutableMap()
            val start = if (chapter == null) lineStart else trained.first().let { it.fenBeforeOpponent ?: it.challenge.fen }
            return TrainingSession(if (line === pack.lines.first()) pack.intro else line.intro, trained, chosen, slots, start, line.id)
        }
    }
}

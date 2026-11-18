package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.random.Random

/** Where the player is in the "Treinar a linha" progression (#366). */
enum class DrillStage { GUIDED, ARROWS, LINEAR, CARDS, RANDOM_CARDS, DONE }

/** Answer to a move offered to [LineDrill]. */
sealed interface DrillStep {
    /** Not on the line; [expectedSan] is what the line plays here (English SAN). */
    data class Wrong(val expectedSan: String) : DrillStep
    data object Right : DrillStep
}

/** One flashcard: a position where the player moves, and every move the lines play from it (line move first). */
private class Card(val fen: String, val answers: List<Move>, val expectedSan: String)

/**
 * "Treinar a linha" as a progression: a guided run (arrows), a repeat with arrows, [LINEAR_RUNS] clean runs without
 * arrows, flashcards of the line's positions, then flashcards of every position of the line and its variations in
 * random order. A run with a wrong move does not count and restarts its stage. A wrong card turns red and goes to the
 * back of the queue until it is answered right (green); the stage ends when every card is green.
 * Moves that are wrong in the unaided stages (linear runs and cards) are counted in [unaidedErrors] for the review grade.
 */
class LineDrill private constructor(
    private val ficha: Ficha,
    private val mainCards: List<Card>,
    private val allCards: List<Card>,
    private val random: Random,
) {
    var stage = DrillStage.GUIDED
        private set
    var linearRunsLeft = LINEAR_RUNS
        private set
    var cardsGreen = 0
        private set
    var cardsTotal = 0
        private set
    /** The last card answer was wrong; cleared by the next answer. */
    var cardRed = false
        private set
    var unaidedErrors = 0
        private set

    /** Cards still to turn green in the current card stage ("faltam N"); a wrong card stays counted. */
    val cardsLeft: Int get() = cardsTotal - cardsGreen

    private var completionClaimed = false

    /** True exactly once, when the drill is done: the caller credits the Elo and the review on that single true. */
    fun claimCompletion(): Boolean {
        if (stage != DrillStage.DONE || completionClaimed) return false
        completionClaimed = true
        return true
    }

    private var trainer = newTrainer()
    private var runErrors = 0
    private var hintShown = false
    private var queue = ArrayDeque<Card>()

    val fen: String get() = if (inCards) queue.firstOrNull()?.fen ?: "" else trainer.fen

    /** The move the line plays now: what the arrow points at and what a flashcard expects. */
    val lineMove: Move? get() = if (inCards) queue.firstOrNull()?.answers?.first() else trainer.expectedMove()

    /** Arrow (from, to) for the line move: always while guided, after a wrong move anywhere in a run. */
    val hintArrow: Pair<String, String>?
        get() = if (inCards || !(stage == DrillStage.GUIDED || stage == DrillStage.ARROWS || hintShown)) null
        else trainer.expectedMove()?.let { it.from to it.to }

    private val inCards get() = stage == DrillStage.CARDS || stage == DrillStage.RANDOM_CARDS

    /** Lets the app make its opening move when the player has the Black pieces. */
    fun start() {
        trainer.appMove()
    }

    fun play(move: Move): DrillStep = when {
        stage == DrillStage.DONE -> DrillStep.Wrong("")
        inCards -> answerCard(move)
        else -> playRun(move)
    }

    private fun newTrainer() = checkNotNull(LineTrainer.of(ficha, ficha.side)) { "checked by of()" }

    private fun playRun(move: Move): DrillStep {
        val step = trainer.play(move)
        if (step is TrainStep.Rejected) {
            runErrors++
            hintShown = true
            if (stage == DrillStage.LINEAR) unaidedErrors++
            return DrillStep.Wrong(step.expectedSan)
        }
        hintShown = false
        if ((step as TrainStep.Accepted).finished) endRun()
        return DrillStep.Right
    }

    private fun endRun() {
        val clean = runErrors == 0
        runErrors = 0
        trainer = newTrainer()
        trainer.appMove()
        if (!clean) return
        when (stage) {
            DrillStage.GUIDED -> stage = DrillStage.ARROWS
            DrillStage.ARROWS -> stage = DrillStage.LINEAR
            DrillStage.LINEAR -> if (--linearRunsLeft == 0) startCards(DrillStage.CARDS, mainCards)
            else -> Unit
        }
    }

    private fun startCards(next: DrillStage, cards: List<Card>) {
        stage = next
        queue = ArrayDeque(cards)
        cardsGreen = 0
        cardsTotal = cards.size
        cardRed = false
    }

    private fun answerCard(move: Move): DrillStep {
        val card = queue.first()
        if (move in card.answers) {
            queue.removeFirst()
            cardsGreen++
            cardRed = false
            if (queue.isEmpty()) finishCards()
            return DrillStep.Right
        }
        queue.addLast(queue.removeFirst())
        cardRed = true
        unaidedErrors++
        return DrillStep.Wrong(card.expectedSan)
    }

    private fun finishCards() {
        if (stage == DrillStage.CARDS && allCards.size > mainCards.size) startCards(DrillStage.RANDOM_CARDS, allCards.shuffled(random))
        else stage = DrillStage.DONE
    }

    companion object {
        const val LINEAR_RUNS = 3

        /** Null when the main line or a variation has an illegal move: such a ficha cannot be trained. */
        fun of(ficha: Ficha, random: Random = Random): LineDrill? {
            if (LineTrainer.of(ficha, ficha.side) == null) return null
            val lines = (listOf(ficha.pgn) + ficha.variations.map { it.pgn }).map { LineTrainer.movesOf(it) ?: return null }
            return LineDrill(ficha, cardsOf(lines.take(1), ficha.side), cardsOf(lines, ficha.side), random)
        }

        private fun cardsOf(lines: List<List<Move>>, side: FichaSide): List<Card> {
            val answers = LinkedHashMap<String, MutableList<Move>>()
            val fens = HashMap<String, String>()
            val sans = HashMap<String, String>()
            for (line in lines) {
                val g = ChessGame.fromFen(ChessGame.STARTING_FEN)
                for (move in line) {
                    if ((g.sideToMove == 'w') == (side == FichaSide.WHITE)) {
                        val key = g.positionKey()
                        val list = answers.getOrPut(key) { mutableListOf() }
                        if (move !in list) list += move
                        fens.putIfAbsent(key, g.fen())
                        sans.putIfAbsent(key, g.san(move))
                    }
                    g.applyMove(move)
                }
            }
            return answers.map { (key, moves) -> Card(fens.getValue(key), moves, sans.getValue(key)) }
        }
    }
}

package app.chesstier.academy.openings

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

/** Skeleton: real behaviour comes after the red commit. */
class LineDrill private constructor() {
    val stage: DrillStage = DrillStage.GUIDED
    val fen: String = ""
    val lineMove: Move? = null
    val hintArrow: Pair<String, String>? = null
    val linearRunsLeft: Int = 0
    val cardsGreen: Int = 0
    val cardsTotal: Int = 0
    val cardRed: Boolean = false
    val unaidedErrors: Int = 0
    fun start() {}
    fun play(move: Move): DrillStep = DrillStep.Right

    companion object {
        fun of(ficha: Ficha, random: Random = Random): LineDrill? = LineDrill()
    }
}

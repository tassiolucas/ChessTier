package app.chesstier.ui

import app.chesstier.chess.ChessGame

/**
 * Board input for the "sit in my seat" challenge (#64): the player moves the opponent's pieces on screen.
 * [onMove] receives a legal UCI move; a promotion goes to [onPromotion] (from, to, choices) so the picker can decide.
 * null = the position cannot be read, so the board stays inert.
 */
internal fun swapInteraction(
    fen: String,
    onMove: (String) -> Unit,
    onPromotion: (from: String, to: String, choices: List<Char>) -> Unit,
): BoardInteraction? {
    val game = runCatching { ChessGame.fromFen(fen) }.getOrNull() ?: return null
    val legal = game.legalMoves()
    return BoardInteraction(
        canPick = { sq -> legal.any { it.from == sq } },
        targetsFrom = { sq -> legal.filter { it.from == sq }.map { it.to }.toSet() },
        onMove = { from, to ->
            val choices = game.promotionChoices(from, to)
            if (choices.isNotEmpty()) onPromotion(from, to, choices)
            else legal.firstOrNull { it.from == from && it.to == to }?.let { onMove(it.uci()) }
        },
    )
}

/**
 * Which input the board gets. While the challenge is open the teaching moment is still open too, so the
 * challenge is checked first; otherwise a teaching moment, a review or a threat question silences the board.
 */
internal fun boardInput(
    play: BoardInteraction?,
    swap: BoardInteraction?,
    swapOpen: Boolean,
    teaching: Boolean,
    reviewing: Boolean,
    askingThreat: Boolean,
): BoardInteraction? = when {
    swapOpen -> swap
    teaching || reviewing || askingThreat -> null
    else -> play
}

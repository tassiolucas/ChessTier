package app.chesstier.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * #62: whether the player is answering "O que ele ameaça?". The question belongs to one live position,
 * so it closes by itself when the position stops being askable or when any move changes it.
 */
class ThreatAsk {
    var asking by mutableStateOf(false)
        private set
    private var canAsk = false
    private var moveCount = 0

    /** Feeds the current position; closes the question when it left the live game or a move was made or taken back. */
    fun sync(canAsk: Boolean, moveCount: Int) {
        if (!canAsk || moveCount != this.moveCount) asking = false
        this.canAsk = canAsk
        this.moveCount = moveCount
    }

    fun ask() { if (canAsk) asking = true }

    /** After an answer, or when a new game starts. */
    fun reset() { asking = false }
}

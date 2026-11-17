package app.chesstier.journey

import app.chesstier.data.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Persisted board-set choice of the player (entry point of the Options menu, #235). */
class BoardPreference(private val store: KeyValueStore) {
    private val state = MutableStateFlow(CommonBoardSet.fromId(store.getString(KEY)))

    /** Observable choice: the UI collects it so a change restyles every board already on screen (#354). */
    val changes: StateFlow<CommonBoardSet> get() = state

    var selected: CommonBoardSet
        get() = CommonBoardSet.fromId(store.getString(KEY))
        private set(value) {
            store.putString(KEY, value.id)
            state.value = value
        }

    /** True until the player has chosen a board once (the first-run welcome asks, #346). */
    val needsFirstChoice: Boolean get() = store.getString(KEY) == null

    fun select(set: CommonBoardSet) {
        selected = set
    }

    private companion object {
        const val KEY = "board_set"
    }
}

/** Which board dresses a match: the opponent's own, or the player's chosen common set. */
sealed interface BoardLook {
    data class OfOpponent(val board: OpponentBoard) : BoardLook
    data class Common(val set: CommonBoardSet) : BoardLook
}

object BoardLooks {
    /** The boss challenge always uses the boss board; trails and residents use the player's choice. */
    fun resolve(opponent: Opponent, boss: Boolean, chosen: CommonBoardSet): BoardLook =
        if (boss) BoardLook.OfOpponent(OpponentBoards.forOpponent(opponent)) else BoardLook.Common(chosen)

    /** Everything but the tutor exam (puzzles, Academia, free play, review) follows the player's saved choice. */
    fun forPlayer(chosen: CommonBoardSet): BoardLook = BoardLook.Common(chosen)
}

/** The board that dresses the match for this look. */
fun BoardLook.board(): OpponentBoard = when (this) {
    is BoardLook.OfOpponent -> board
    is BoardLook.Common -> CommonBoards.of(set)
}

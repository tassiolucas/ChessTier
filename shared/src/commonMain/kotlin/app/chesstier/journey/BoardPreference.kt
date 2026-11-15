package app.chesstier.journey

import app.chesstier.data.KeyValueStore

/** Persisted board-set choice of the player (entry point of the Options menu, #235). */
class BoardPreference(private val store: KeyValueStore) {
    var selected: CommonBoardSet
        get() = CommonBoardSet.fromId(store.getString(KEY))
        private set(value) = store.putString(KEY, value.id)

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
}

/** The board that dresses the match for this look. Common sets share the generic pieces until their art arrives. */
fun BoardLook.board(): OpponentBoard = when (this) {
    is BoardLook.OfOpponent -> board
    is BoardLook.Common -> CommonBoards.of(set)
}

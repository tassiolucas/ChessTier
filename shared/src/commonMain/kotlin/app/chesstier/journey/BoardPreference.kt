package app.chesstier.journey

import app.chesstier.data.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Persisted board-set choice of the player (entry point of the Options menu, #235). */
class BoardPreference(private val store: KeyValueStore) {
    private val state = MutableStateFlow(CommonBoardSet.fromId(store.getString(KEY)))

    /** Observable choice: the UI collects it so a change restyles every board already on screen (#354). */
    val changes: StateFlow<CommonBoardSet> get() = state

    private val tutorState = MutableStateFlow(store.getString(KEY_TUTOR)?.takeIf { it.isNotEmpty() })

    /** Observable tutor-board choice (null = common set), so picking a tutor board restyles the whole app (#495). */
    val tutorChanges: StateFlow<String?> get() = tutorState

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
        store.putString(KEY_TUTOR, "")
        tutorState.value = null
    }

    /** Tutor whose board dresses the player's games (#369); null means the common set. */
    val selectedTutorId: String? get() = store.getString(KEY_TUTOR)?.takeIf { it.isNotEmpty() }

    /** Picks a defeated tutor's board; ignored when that tutor is not in [unlocked]. */
    fun selectTutor(id: String, unlocked: Collection<String>) {
        if (id !in unlocked) return
        store.putString(KEY_TUTOR, id)
        tutorState.value = id
    }

    /** The look of the player's games: the chosen tutor's board while still unlocked, else the common set. */
    fun look(unlocked: Collection<String>): BoardLook {
        val tutor = selectedTutorId?.takeIf { it in unlocked }?.let(Roster::byId)
        return if (tutor != null) BoardLook.OfOpponent(OpponentBoards.forOpponent(tutor)) else BoardLook.Common(selected)
    }

    private companion object {
        const val KEY = "board_set"
        const val KEY_TUTOR = "board_tutor"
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

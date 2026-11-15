package app.chesstier.map

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Opponent
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.opponentRevealed

enum class StopStatus { Beaten, Current, Locked }

/** What the card of an open stop offers. The challenge button is shown but inert until the floor allows it. */
data class StopActions(val challengeEnabled: Boolean, val isRematch: Boolean)

/** One of the 12 stops of the map, derived from the opponent and the floor progress. */
data class MapStopUi(val opponent: Opponent, val status: StopStatus, val progress: FloorProgress, val revealed: Boolean = true) {
    val floor: Int get() = opponent.floor
    val canOpen: Boolean get() = status != StopStatus.Locked

    /** Null for a locked stop: it never opens actions. */
    val actions: StopActions?
        get() = when (status) {
            StopStatus.Locked -> null
            StopStatus.Beaten -> StopActions(challengeEnabled = true, isRematch = true)
            StopStatus.Current -> StopActions(challengeEnabled = progress is FloorProgress.ChallengeOpen, isRematch = false)
        }
}

/** Map screen state, built without Compose. Stops are in floor order (floor 1 first, drawn at the bottom). */
data class MapUiState(val stops: List<MapStopUi>, val selectedFloor: Int) {
    init {
        require(stops.size == Roster.FLOORS) { "expected ${Roster.FLOORS} stops" }
        require(stops.getOrNull(selectedFloor - 1)?.canOpen == true) { "selected stop is not open: $selectedFloor" }
    }

    val selected: MapStopUi get() = stops[selectedFloor - 1]

    /** The stop the player is on; null once every floor is won. */
    val current: MapStopUi? get() = stops.firstOrNull { it.status == StopStatus.Current }

    /** Taps on locked or unknown stops are ignored. */
    fun select(floor: Int): MapUiState =
        if (stops.getOrNull(floor - 1)?.canOpen == true) copy(selectedFloor = floor) else this

    /** Index of the list item the map opens on, keeping the stop below it in view. */
    val initialScrollIndex: Int get() = (selectedFloor - 2).coerceAtLeast(0)

    companion object {
        fun from(journey: JourneyProgress, trail: LessonProgress = LessonProgress()): MapUiState {
            val stops = Roster.all.map { opponent ->
                val progress = journey.floors[opponent.floor - 1]
                val status = when (progress) {
                    FloorProgress.Won -> StopStatus.Beaten
                    FloorProgress.Locked -> StopStatus.Locked
                    else -> StopStatus.Current
                }
                MapStopUi(opponent, status, progress, opponentRevealed(opponent, progress, trail))
            }
            return MapUiState(stops, selectedFloor = journey.currentFloor)
        }
    }
}

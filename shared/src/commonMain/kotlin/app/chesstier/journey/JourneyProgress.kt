package app.chesstier.journey

import kotlinx.serialization.Serializable

/** Result of a finished challenge: new journey state and the player's new rating. */
data class ChallengeOutcome(val journey: JourneyProgress, val rating: Int)

/** When an insignia was won ([date], ISO timestamp) and the player's Elo right after that win. */
@Serializable
data class Conquest(val date: String, val elo: Int)

/** Progress over the 12 floors. Floor 1 is always reachable; a Won floor unlocks the next. */
@Serializable
data class JourneyProgress(
    val floors: List<FloorProgress> = initialFloors(),
    /** Per opponent id; saves from before this field decode as empty (insignias already won have no date). */
    val conquests: Map<String, Conquest> = emptyMap(),
) {
    init {
        require(floors.size == Roster.FLOORS) { "expected ${Roster.FLOORS} floors, got ${floors.size}" }
        require(floors.first() != FloorProgress.Locked) { "floor 1 cannot be locked" }
        floors.zipWithNext().forEach { (a, b) ->
            require(b == FloorProgress.Locked || a == FloorProgress.Won) { "floor unlocked before previous was won" }
        }
    }

    fun floor(n: Int): FloorProgress? = floors.getOrNull(n - 1)

    /** First floor not yet won (the last one once everything is won). */
    val currentFloor: Int
        get() = floors.indexOfFirst { it != FloorProgress.Won }.let { if (it < 0) Roster.FLOORS else it + 1 }

    /** Insignias earned, in floor order. */
    val insignias: List<FloorInsignia>
        get() = Roster.all.filter { floors[it.floor - 1] == FloorProgress.Won }.map { it.insignia }

    /** Training lesson; null when the floor does not accept it. Never touches the rating. */
    fun completeLesson(n: Int): JourneyProgress? = replace(n, floor(n)?.completeLesson())

    /** Opens the challenge of floor [n] after the tutor's lessons; null if the floor is locked or already won. */
    fun openExam(n: Int): JourneyProgress? = replace(n, floor(n)?.openExam())

    /**
     * Win: insignia, Elo added, next floor unlocked. Draw or loss: challenge stays open.
     * [score] is 1.0 win, 0.5 draw, 0.0 loss. The rating changes only here.
     */
    fun finishChallenge(n: Int, score: Double, rating: Int, date: String = app.chesstier.platform.isoTimestamp()): ChallengeOutcome? {
        val opponent = Roster.forFloor(n) ?: return null
        val next = floor(n)?.finishChallenge(won = score == 1.0) ?: return null
        val raw = ChallengeElo.update(rating, opponent.challengeEngineElo, score)
        // Beating the boss lands on the top of the band (the next band's start); a defeat stays inside the band.
        val newRating = if (next == FloorProgress.Won) opponent.eloMax else raw.coerceIn(opponent.eloMin, maxOf(opponent.eloMin, minOf(raw, rating)))
        val updated = replace(n, next) ?: return null
        val unlocked = if (next == FloorProgress.Won) updated.withConquest(opponent.id, Conquest(date, newRating)).unlockNext(n) else updated
        return ChallengeOutcome(unlocked, newRating)
    }

    private fun withConquest(opponentId: String, conquest: Conquest) = copy(conquests = conquests + (opponentId to conquest))

    private fun unlockNext(n: Int): JourneyProgress {
        val following = floor(n + 1)?.unlock() ?: return this
        return replace(n + 1, following) ?: this
    }

    private fun replace(n: Int, next: FloorProgress?): JourneyProgress? {
        if (next == null || n !in 1..Roster.FLOORS) return null
        return copy(floors = floors.toMutableList().also { it[n - 1] = next })
    }

    companion object {
        fun initialFloors(): List<FloorProgress> =
            listOf(FloorProgress.Unlocked) + List(Roster.FLOORS - 1) { FloorProgress.Locked }
    }
}

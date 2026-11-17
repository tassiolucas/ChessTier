package app.chesstier.lessons

import app.chesstier.journey.Roster

/** A neighbourhood resident who challenges the player in a game stop, before the tutor (#368). */
data class Resident(val id: String, val tutorId: String, val place: String, val stop: Int, val elo: Int) {
    /** String resource key of the resident's name; the domain never carries display text. */
    val nameKey: String get() = "resident_${id}_name"

    /** Portrait inside the tutor's asset pack; a generic local placeholder is shown until it exists. */
    val portraitPath: String get() = "v1/$tutorId/npcs/$id.png"
}

/** Who stands behind each game stop of a trail. Puzzle stops have no resident. */
object ResidentRoster {
    /** Stops are spread over the floor's Elo band: the stop number over [STOPS_PLUS_ONE] steps, so the top stays below the tutor. */
    fun forStop(trail: TutorLessons, stop: Lesson): Resident? {
        if (stop.kind is LessonFormat.Puzzles) return null
        val band = checkNotNull(Roster.byId(trail.tutorId)) { "no floor for tutor ${trail.tutorId}" }
        val elo = band.eloMin + stop.number * (band.eloMax - band.eloMin) / STOPS_PLUS_ONE
        return Resident("${trail.tutorId}_${stop.number}", trail.tutorId, trail.theme, stop.number, elo)
    }

    private const val STOPS_PLUS_ONE = TutorLessons.STOPS + 1
}

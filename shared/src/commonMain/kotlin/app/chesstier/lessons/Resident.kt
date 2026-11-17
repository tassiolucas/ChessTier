package app.chesstier.lessons

/** A neighbourhood resident who challenges the player in a game stop, before the tutor (#368). */
data class Resident(val id: String, val tutorId: String, val place: String, val stop: Int, val elo: Int) {
    /** String resource key of the resident's name; the domain never carries display text. */
    val nameKey: String get() = "resident_${id}_name"

    /** Portrait inside the tutor's asset pack; a generic local placeholder is shown until it exists. */
    val portraitPath: String get() = "v1/$tutorId/npcs/$id.png"
}

/** Who stands behind each game stop of a trail. Puzzle stops have no resident. */
object ResidentRoster {
    fun forStop(trail: TutorLessons, stop: Lesson): Resident? = null
}

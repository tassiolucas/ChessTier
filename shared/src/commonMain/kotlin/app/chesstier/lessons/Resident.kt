package app.chesstier.lessons

/** One of the 48 neighbourhood residents (#368): four per floor; the slot decides which game stops (9-15) they play. */
class ResidentProfile(val floor: Int, val slot: Char, val tutorId: String, val place: String, val stops: List<Int>, val elos: List<Int>) {
    val id: String get() = "${tutorId}_$slot"
    val nameKey: String get() = ""
    val roleKey: String get() = ""
    val challengeKey: String get() = ""
    val winKey: String get() = ""
    val loseKey: String get() = ""
    fun eloAt(stop: Int): Int = 0
}

/** A resident met at one game stop: [elo] is the bot strength of that stop. */
data class Resident(val profile: ResidentProfile, val stop: Int) {
    val id: String get() = profile.id
    val place: String get() = profile.place
    val elo: Int get() = profile.eloAt(stop)
    val nameKey: String get() = profile.nameKey
    val portraitPath: String get() = "v1/${profile.tutorId}/npcs/${profile.slot}.png"

    /** Closing line key: the win line when the player won, otherwise the lose line (defeat, draw or abandon). */
    fun closingKey(playerScore: Double?): String = ""
}

object ResidentRoster {
    val all: List<ResidentProfile> = emptyList()

    fun forStop(trail: TutorLessons, stop: Lesson): Resident? = null
}

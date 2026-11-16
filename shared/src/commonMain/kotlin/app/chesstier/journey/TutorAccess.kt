package app.chesstier.journey

import app.chesstier.lessons.TutorLessons

/** Who can be entered from the Aulas map: the floor must be released and the tutor must have lessons. */
object TutorAccess {
    fun canEnter(journey: JourneyProgress, tutorId: String): Boolean {
        val tutor = Roster.byId(tutorId) ?: return false
        val hasLessons = TutorLessons.all.firstOrNull { it.tutorId == tutorId }?.lessons?.isNotEmpty() == true
        return hasLessons && journey.floor(tutor.floor) != FloorProgress.Locked
    }
}

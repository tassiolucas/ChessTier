package app.chesstier.lessons

import app.chesstier.journey.Roster

/**
 * Bot strength in lessons 9-15 of each tutor (the games; 1-8 are puzzles). One ladder per floor: the offsets above the
 * floor's Elo minimum are fixed (docs/specs/368-moradores.md, only the Elo rule of that spec is still in force).
 */
object LessonMatchStrength {
    private const val FIRST_GAME = 9
    private val NARROW_BAND = listOf(20, 50, 80, 110, 140, 170, 190)
    private val WIDE_BAND = listOf(40, 100, 160, 220, 280, 340, 380)

    /** Elo of the bot at lesson [number] of [floor]; null for puzzle lessons and unknown floors. */
    fun eloAt(floor: Int, number: Int): Int? {
        val band = Roster.forFloor(floor) ?: return null
        val offsets = if (band.eloMax - band.eloMin == 400) WIDE_BAND else NARROW_BAND
        return offsets.getOrNull(number - FIRST_GAME)?.let { band.eloMin + it }
    }

    fun forStop(trail: TutorLessons, stop: Lesson): Int? {
        if (stop.kind is LessonFormat.Puzzles) return null
        val floor = Roster.all.firstOrNull { it.id == trail.tutorId }?.floor ?: return null
        return eloAt(floor, stop.number)
    }
}

package app.chesstier.puzzle

import kotlin.random.Random

/** Free training: a random review of the lesson positions the player has already solved, across every floor pack. */
object LessonReview {
    /** One random position of [packs] whose id is in [solved]; null when none was solved yet. */
    fun pick(packs: List<LessonPack>, solved: Set<String>, random: Random): LessonPosition? =
        packs.flatMap { it.positions }.filter { it.id in solved }.distinctBy { it.id }.randomOrNull(random)
}

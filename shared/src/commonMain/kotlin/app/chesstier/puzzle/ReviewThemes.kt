package app.chesstier.puzzle

import app.chesstier.insight.Concept
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonTheme
import app.chesstier.lessons.LessonsProgress
import app.chesstier.lessons.TutorLessons

/** One theme row of the free-play home: the puzzles of [concept] that are due for review today. */
data class ThemeReview(val concept: Concept, val due: List<String>)

/** Which themes the player met in the lessons and how many of their puzzles are due (#309). */
object ReviewThemes {
    /** Themes met in the lessons, in trail order; only the ones the puzzle bank can serve. */
    fun seen(lessons: LessonsProgress): List<Concept> = TutorLessons.all.flatMap { trail ->
        val progress = lessons.of(trail.tutorId)
        trail.lessons.filter { it.number <= progress.completed || (it.number == progress.completed + 1 && progress.positionsSolved > 0) }
            .mapNotNull { (it.kind as? LessonFormat.Puzzles)?.theme?.let(::conceptOf) }
    }.distinct()

    /** The bank theme of a lesson theme: its own concept, else the one of its Lichess tags. */
    fun conceptOf(theme: LessonTheme): Concept? = theme.concept ?: theme.lichess.firstNotNullOfOrNull(LichessThemes::concept)

    /** One row per seen theme; a due puzzle counts for the first seen theme it belongs to. */
    fun themes(seen: List<Concept>, training: PuzzleTraining, bank: PuzzleBank, nowMs: Long): List<ThemeReview> {
        val conceptsById = bank.puzzles.associate { it.id to it.concepts }
        val dueByConcept = mutableMapOf<Concept, MutableList<String>>()
        for (id in training.scheduler.due(nowMs)) {
            val concept = seen.firstOrNull { it in conceptsById[id].orEmpty() } ?: continue
            dueByConcept.getOrPut(concept) { mutableListOf() }.add(id)
        }
        return seen.map { ThemeReview(it, dueByConcept[it].orEmpty()) }
    }
}

package app.chesstier

import app.chesstier.lessons.LessonTheme
import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.PuzzleBank

/**
 * Lesson positions for tests that only need "some position of every Sarah theme" (AC-AUL-37: a stop never draws from
 * the general bank any more, so the facade needs a floor pack). Every position carries all the tags of floor 1.
 */
fun PuzzleBank.asSarahPack(): LessonPack {
    val tags = LessonTheme.entries.flatMap { it.lichess }.toSet()
    return LessonPack(1, 400..800, puzzles.map { LessonPosition(it.id, it.fen, it.solution, it.rating, tags) })
}

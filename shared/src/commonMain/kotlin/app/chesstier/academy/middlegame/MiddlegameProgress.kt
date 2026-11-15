package app.chesstier.academy.middlegame

import app.chesstier.data.KeyValueStore

/** Saved progress of the Middlegame lessons. */
class MiddlegameProgressStore(
    private val store: KeyValueStore,
    private val lessons: List<MiddlegameLesson> = MiddlegameCatalog.lessons,
) {
    fun isDone(lessonId: String): Boolean = false
    fun markDone(lessonId: String) {}
    fun doneIn(section: MiddlegameSection): Int = 0
}

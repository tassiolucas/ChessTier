package app.chesstier.academy.notation

import app.chesstier.data.KeyValueStore

/** Saved progress of the notation course ("academy-notation.v1"): ids of the exercises solved. */
class NotationProgressStore(private val store: KeyValueStore, private val exercises: List<NotationExercise>) {
    fun isDone(id: String): Boolean = false
    fun markDone(id: String) {}
    fun doneCount(): Int = 0
}

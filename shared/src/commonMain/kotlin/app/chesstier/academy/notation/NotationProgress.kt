package app.chesstier.academy.notation

import app.chesstier.data.KeyValueStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class Saved(val done: Set<String> = emptySet())

/** Saved progress of the notation course ("academy-notation.v1"): ids of the exercises solved. */
class NotationProgressStore(private val store: KeyValueStore, exercises: List<NotationExercise> = NotationCourse.exercises) {
    private val known = exercises.map { it.id }.toSet()

    fun isDone(id: String): Boolean = id in load()

    /** Idempotent; ids that are not exercises are ignored. */
    fun markDone(id: String) {
        if (id !in known) return
        val done = load()
        if (id in done) return
        store.putString(KEY, json.encodeToString(Saved.serializer(), Saved(done + id)))
    }

    fun doneCount(): Int = load().size

    /** Boundary: unreadable JSON starts fresh; ids that are no longer exercises are dropped. */
    private fun load(): Set<String> {
        val text = store.getString(KEY) ?: return emptySet()
        return runCatching { json.decodeFromString(Saved.serializer(), text).done }.getOrDefault(emptySet()) intersect known
    }

    private companion object {
        const val KEY = "academy-notation.v1"
        val json = Json { ignoreUnknownKeys = true }
    }
}

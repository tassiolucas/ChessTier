package app.chesstier.academy.middlegame

import app.chesstier.data.KeyValueStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class Saved(val done: Set<String> = emptySet())

/** Saved progress of the Middlegame lessons ("academy-middlegame.v1"): a set of finished lesson ids. */
class MiddlegameProgressStore(
    private val store: KeyValueStore,
    private val lessons: List<MiddlegameLesson> = MiddlegameCatalog.lessons,
) {
    private val known = lessons.map { it.id }.toSet()

    fun isDone(lessonId: String): Boolean = lessonId in load()

    /** Idempotent; ids that are not lessons are ignored. */
    fun markDone(lessonId: String) {
        if (lessonId !in known) return
        val done = load()
        if (lessonId in done) return
        store.putString(KEY, json.encodeToString(Saved.serializer(), Saved(done + lessonId)))
    }

    fun doneIn(section: MiddlegameSection): Int = lessons.count { it.section == section && it.id in load() }

    /** Boundary: unreadable JSON starts fresh; ids that are no longer lessons are dropped. */
    private fun load(): Set<String> {
        val text = store.getString(KEY) ?: return emptySet()
        return runCatching { json.decodeFromString(Saved.serializer(), text).done }.getOrDefault(emptySet()) intersect known
    }

    private companion object {
        const val KEY = "academy-middlegame.v1"
        val json = Json { ignoreUnknownKeys = true }
    }
}

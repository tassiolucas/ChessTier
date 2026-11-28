package app.chesstier.mistakes

import app.chesstier.data.KeyValueStore
import kotlinx.serialization.json.Json

/** Persistent home of the [MistakeLog] (#569): a JSON string in the app's key-value store; anything unreadable is an empty log. */
class MistakeStore(private val store: KeyValueStore) {
    fun load(): MistakeLog =
        store.getString(KEY)?.let { runCatching { json.decodeFromString(MistakeLog.serializer(), it) }.getOrNull() }
            ?.let { log -> MistakeLog(log.entries.filter(::valid)) } ?: MistakeLog()

    fun save(log: MistakeLog) = store.putString(KEY, json.encodeToString(MistakeLog.serializer(), log))

    /** Saved JSON is a boundary too: an entry whose position or move no longer makes sense is dropped, not trusted. */
    private fun valid(e: MistakeEntry): Boolean =
        MistakeCandidate.of(e.origin, e.fen, e.bestUci, e.source, e.theme)?.id == e.id && e.misses >= 1

    private companion object {
        const val KEY = "mistake_log"
        val json = Json { ignoreUnknownKeys = true }
    }
}

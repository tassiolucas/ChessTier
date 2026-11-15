package app.chesstier.academy

import app.chesstier.data.KeyValueStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Last item the player studied; "Continuar de onde parou" opens it. [title] and [detail] are shown as written by the area. */
@Serializable
data class AcademyResume(val areaKey: String, val itemId: String, val title: String, val detail: String)

/** Persists only the last-used point of the Academia; each area keeps its own progress. */
class AcademyStore(private val store: KeyValueStore) {
    private val json = Json { ignoreUnknownKeys = true }

    fun record(resume: AcademyResume) = store.putString(KEY, json.encodeToString(resume))

    /** Null when nothing was saved or the saved text is not a valid resume (boundary). */
    fun resume(): AcademyResume? =
        store.getString(KEY)?.let { runCatching { json.decodeFromString<AcademyResume>(it) }.getOrNull() }

    private companion object {
        const val KEY = "academy_resume"
    }
}

package app.chesstier.academy.openings

import kotlinx.serialization.json.Json

/** Boundary: reads the versioned ficha JSON; bad input yields null, never a throw. */
object FichaBookReader {
    private val json = Json { ignoreUnknownKeys = false }

    fun parse(text: String): FichaBook? = runCatching { json.decodeFromString<FichaBook>(text) }.getOrNull()
}

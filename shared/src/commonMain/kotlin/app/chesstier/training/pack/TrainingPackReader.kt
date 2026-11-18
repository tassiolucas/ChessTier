package app.chesstier.training.pack

import kotlinx.serialization.json.Json

/** Boundary: reads a pack JSON; malformed input or an unknown schema version yields null, never a throw. */
object TrainingPackReader {
    private val json = Json { ignoreUnknownKeys = false }

    fun parse(text: String): TrainingPack? =
        runCatching { json.decodeFromString<TrainingPack>(text) }.getOrNull()?.takeIf { it.schema == TrainingPack.SCHEMA }
}

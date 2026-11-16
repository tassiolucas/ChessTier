package app.chesstier

import app.chesstier.data.PlayerProfile
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

/** Profiles saved while the board-style setting existed keep loading (#137). */
class LegacyBoardStyleProfileTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun savedBoardStyleStillDecodes() {
        val p = json.decodeFromString(PlayerProfile.serializer(), """{"name":"Ana","boardStyle":"madeira"}""")
        assertEquals("madeira", p.boardStyle)
        assertEquals("Ana", p.name)
    }

    @Test
    fun profileWithoutBoardStyleGetsDefault() {
        assertEquals("jornal", json.decodeFromString(PlayerProfile.serializer(), "{}").boardStyle)
    }
}

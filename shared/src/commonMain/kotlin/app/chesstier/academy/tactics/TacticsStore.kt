package app.chesstier.academy.tactics

import app.chesstier.data.KeyValueStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class TacticsState(
    val rating: Glicko2Rating = Glicko2Rating(),
    val solved: Set<String> = emptySet(),
    val woodpecker: WoodpeckerProgress = WoodpeckerProgress(),
    /** Catalog theme key to the puzzle ids solved clean in it. Saves from before #304's follow-up lack it (empty). */
    val solvedByTheme: Map<String, Set<String>> = emptyMap(),
) {
    /** Marks [id] solved and files it under each of its [themes] that the catalog offers. */
    fun withSolved(id: String, themes: Set<String>): TacticsState {
        val byTheme = solvedByTheme.toMutableMap()
        themes.filter { TacticsCatalog.byKey(it) != null }.forEach { byTheme[it] = (byTheme[it] ?: emptySet()) + id }
        return copy(solved = solved + id, solvedByTheme = byTheme)
    }

    /**
     * AC-TRE-29 (#984): o nível em táticas a usar para uma pessoa de Elo [elo] no tanque. Quem nunca resolveu puzzle começa perto do
     * Elo dela (no mínimo [MIN_SEED], o piso do banco), não em 1500; quem já tem nível guarda o seu.
     */
    fun ratingFor(elo: Int): Glicko2Rating =
        if (rating.isUnrated) rating.copy(rating = elo.coerceAtLeast(MIN_SEED).toDouble()) else rating

    fun solvedIn(themeKey: String): Int = solvedByTheme[themeKey]?.size ?: 0

    /** For the Academy card: themes with at least one solved puzzle, out of all catalog themes. */
    fun themeProgress(): ThemeProgress =
        ThemeProgress(started = TacticsCatalog.themes.count { solvedIn(it.key) > 0 }, total = TacticsCatalog.themes.size)
}

internal const val MIN_SEED = 400

data class ThemeProgress(val started: Int, val total: Int)

/** Boundary for the saved tactics progress: anything unreadable becomes a fresh [TacticsState]. */
class TacticsStore(private val store: KeyValueStore) {
    fun load(): TacticsState =
        store.getString(KEY)?.let { runCatching { json.decodeFromString<TacticsState>(it) }.getOrNull() } ?: TacticsState()

    fun save(state: TacticsState) = store.putString(KEY, json.encodeToString(TacticsState.serializer(), state))

    private companion object {
        const val KEY = "academy_tactics_state"
        val json = Json { ignoreUnknownKeys = true }
    }
}

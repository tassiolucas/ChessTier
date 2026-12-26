package app.chesstier.academy.openings

import app.chesstier.data.GameRecord
import app.chesstier.data.KeyValueStore
import app.chesstier.data.playerScore
import app.chesstier.history.MatchKind
import app.chesstier.platform.logError
import app.chesstier.training.learn.Chapters
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.session.TrainingSession
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the Treino livre needs to know about an opening pack without loading it: its name and how many chapters it trains in (0 = whole). */
@Serializable
data class PackFacts(val id: String, val title: String, val chapters: Int) {
    companion object {
        fun of(pack: TrainingPack): PackFacts {
            val moves = TrainingSession.of(pack)?.moveCount ?: 0
            return PackFacts(pack.id, pack.title, Chapters.of(moves).size.takeIf { it > 1 } ?: 0)
        }
    }
}

/** An opening the player plays often enough to be a habit, as the Treino livre lists it (see [OpeningHistory.played]). */
@Serializable
data class PlayedFacts(val packId: String, val title: String, val lineId: String, val games: Int, val window: Int, val lastPlayedAtMs: Long?)

/**
 * The answer of the history analysis for one set of games ([fingerprint]): the candidates for the Academia card and the openings played.
 * Small and saved on the device, so reading it costs nothing and the analysis (book, replay of the games, packs) is not repeated.
 */
@Serializable
data class HistoryInsights(val fingerprint: String, val suggestions: List<OpeningSuggestion>, val played: List<PlayedFacts>) {
    companion object {
        fun build(fingerprint: String, games: List<OpeningGame>, packs: Map<String, TrainingPack>) = HistoryInsights(
            fingerprint, OpeningHistory.suggestions(games, packs),
            OpeningHistory.played(games, packs).map { PlayedFacts(it.pack.id, it.pack.title, it.lineId, it.games, it.window, it.lastPlayedAtMs) },
        )
    }
}

/** Identifies the games the analysis reads (same rules as [OpeningHistory.read], without replaying anything): a new game changes it. */
object HistoryFingerprint {
    fun of(records: List<GameRecord>): String =
        records.asSequence()
            .filter { it.startFen == null && MatchKind.of(it) != MatchKind.LESSON && playerScore(it.result, it.userColor) != null }
            .take(OpeningHistory.WINDOW)
            .joinToString("|") { "${it.id}:${it.result}:${it.userColor}" }
}

@Serializable
private class SavedInsights(val version: String, val insights: HistoryInsights)

@Serializable
private class SavedFacts(val version: String, val facts: Map<String, PackFacts>)

/**
 * Saved insights and pack facts. Boundary: a missing, damaged, other-games or other-[version] save reads as "nothing" (an app update that
 * changes the embedded book or packs, or this analysis, must not keep titles, lines or chapter counts of the old content).
 */
class HistoryInsightsStore(private val store: KeyValueStore, private val version: String = ContentVersion.STAMP) {
    private var memo: HistoryInsights? = null

    /** The saved insights, only when they are for exactly [fingerprint]. */
    fun peek(fingerprint: String): HistoryInsights? {
        memo?.takeIf { it.fingerprint == fingerprint }?.let { return it }
        val saved = store.getString(KEY)?.let { runCatching { json.decodeFromString(SavedInsights.serializer(), it) }.getOrNull() }
        return saved?.takeIf { it.version == version }?.insights?.takeIf { it.fingerprint == fingerprint }?.also { memo = it }
    }

    fun save(insights: HistoryInsights) {
        memo = insights
        runCatching { store.putString(KEY, json.encodeToString(SavedInsights.serializer(), SavedInsights(version, insights))) }.onFailure { logError("Falha ao salvar a leitura do histórico", it) }
    }

    fun packFacts(): Map<String, PackFacts> =
        store.getString(FACTS_KEY)?.let { runCatching { json.decodeFromString(SavedFacts.serializer(), it) }.getOrNull() }
            ?.takeIf { it.version == version }?.facts.orEmpty()

    fun savePackFacts(facts: Map<String, PackFacts>) {
        runCatching { store.putString(FACTS_KEY, json.encodeToString(SavedFacts.serializer(), SavedFacts(version, facts))) }.onFailure { logError("Falha ao salvar os pacotes de abertura", it) }
    }

    private companion object {
        const val KEY = "academy-history-insights.v2"
        const val FACTS_KEY = "academy-pack-facts.v2"
        val json = Json { ignoreUnknownKeys = true }
    }
}

/**
 * What a screen may use right now ([ready], never computes) and the work done off the main thread to have it next time ([refresh]).
 * A screen never waits for the answer and never inserts it after it was drawn, so nothing jumps under the player's finger.
 */
class HistoryInsightsAccess(private val store: HistoryInsightsStore) {
    fun ready(records: List<GameRecord>): HistoryInsights? = store.peek(HistoryFingerprint.of(records))

    fun packFacts(): Map<String, PackFacts> = store.packFacts()

    /** Computes and saves the answer for [records] unless it is already saved; true when it did the work. [compute] null = could not (no book): nothing saved. */
    suspend fun refresh(records: List<GameRecord>, compute: suspend (fingerprint: String) -> HistoryInsights?): Boolean {
        val fingerprint = HistoryFingerprint.of(records)
        if (store.peek(fingerprint) != null) return false
        val answer = compute(fingerprint) ?: return false
        store.save(answer)
        return true
    }

    /** Saves the facts of the packs in [ids] that are not saved yet; true when it saved any. */
    suspend fun refreshPackFacts(ids: Set<String>, load: suspend (String) -> PackFacts?): Boolean {
        val known = store.packFacts()
        val found = ids.filter { it !in known }.mapNotNull { load(it) }
        if (found.isEmpty()) return false
        store.savePackFacts(known + found.associateBy { it.id })
        return true
    }
}

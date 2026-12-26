package app.chesstier.academy.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.chesstier.TrainingFacade
import app.chesstier.academy.openings.HistoryInsights
import app.chesstier.academy.openings.OpeningHistory
import app.chesstier.academy.openings.OpeningSuggestion
import app.chesstier.academy.openings.PackFacts
import app.chesstier.assets.TrainingPackLibrary
import app.chesstier.data.GameRecord
import app.chesstier.ui.openingBookSources
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The history analysis reads only the packs that ship with the app: the library the training screens use asks the network for its manifest
 * on every pack, which is what made the card show up tens of seconds late on a cold open (#467). Names and line ids are the same.
 */
private val bundledPacks = TrainingPackLibrary(null, BundledTrainingPacks)

/** The slow part, off the main thread: the book, the replay of the newest games and the packs they went through. Null = no book (try next time). */
internal suspend fun computeHistoryInsights(records: List<GameRecord>, fingerprint: String): HistoryInsights? {
    val tree = openingBookSources.load()?.tree ?: return null
    val read = OpeningHistory.read(records, tree)
    val packs = OpeningHistory.packIds(read).mapNotNull { id -> bundledPacks.pack("openings", id)?.let { id to it } }.toMap()
    return HistoryInsights.build(fingerprint, read, packs)
}

internal suspend fun loadPackFacts(id: String): PackFacts? = bundledPacks.pack("openings", id)?.let(PackFacts::of)

/** Runs [work] off the main thread; the history is a bonus, so a failure only means "nothing this time". */
internal suspend fun quietly(work: suspend () -> Unit) {
    try {
        withContext(Dispatchers.Default) { work() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // a broken save, pack or book must never break the Academia
    }
}

/**
 * The line the player's own games point to (#467), or null. It is read from the saved answer at the first composition: the card is
 * there when the screen is first drawn or not at all, never inserted later (nothing jumps under the finger). When the answer is not
 * saved for the current games it is computed in the background and shown from the next open. [shownOpeningId] is the opening the
 * "Continuar" card already shows: the card then takes the next candidate.
 */
@Composable
fun rememberOpeningSuggestion(facade: TrainingFacade, shownOpeningId: String?): OpeningSuggestion? {
    val games by facade.recentGames.collectAsState()
    val ready = remember(games) { facade.historyInsights.ready(games) }
    LaunchedEffect(games) { quietly { facade.historyInsights.refresh(games) { computeHistoryInsights(games, it) } } }
    return ready?.suggestions?.firstOrNull { it.packId != shownOpeningId }
}

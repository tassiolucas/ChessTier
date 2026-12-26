package app.chesstier.academy.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.chesstier.academy.openings.OpeningHistory
import app.chesstier.academy.openings.OpeningSuggestion
import app.chesstier.data.GameRecord
import app.chesstier.ui.openingBookSources
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The line the player's own [games] point to (#467), or null while there is too little history, the book or a pack is missing.
 * Read off the main thread, only when the Academy is opened, and only the newest games; it changes as new games are saved.
 */
@Composable
fun rememberOpeningSuggestion(games: List<GameRecord>): OpeningSuggestion? {
    val packs = LocalTrainingPacks.current
    var suggestion by remember { mutableStateOf<OpeningSuggestion?>(null) }
    LaunchedEffect(games, packs) {
        suggestion = try {
            withContext(Dispatchers.Default) {
                val tree = openingBookSources.load()?.tree ?: return@withContext null
                val read = OpeningHistory.read(games, tree)
                val loaded = OpeningHistory.packIds(read).mapNotNull { id -> packs.pack("openings", id)?.let { id to it } }.toMap()
                OpeningHistory.suggest(read, loaded)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null // the suggestion is a bonus: a broken save or pack must never break the Academy
        }
    }
    return suggestion
}

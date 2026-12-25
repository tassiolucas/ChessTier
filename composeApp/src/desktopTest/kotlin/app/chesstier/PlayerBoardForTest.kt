package app.chesstier

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.ProvidePlayerBoard

/**
 * The board every screen wears in the app: `App` wraps the whole UI in [ProvidePlayerBoard] with the player's preference (default
 * Clássico). Screens rendered by tests go through the same path, never through the bare `LocalChessStyle` fallback (Jornal), which is
 * not a board of the game. A screen whose real route uses `boardLookFor` (the tutor's board) must not use this helper.
 */
@Composable
fun AppPlayerBoard(content: @Composable () -> Unit) {
    val preference = remember { BoardPreference(InMemoryKeyValueStore()) }
    ProvidePlayerBoard(preference, content = content)
}

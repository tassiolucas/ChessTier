package app.chesstier.academy.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.ProvidePlayerBoard

/**
 * AC-TAB-12: screen tests wear the board the app gives the screen, the player's (default preference: Clássico), through the same
 * ProvidePlayerBoard that wraps every route in the app. Never render a screen without it (the fallback style is not a board the player has).
 */
@Composable
internal fun AppBoard(night: Boolean = false, content: @Composable () -> Unit) {
    val preference = remember { BoardPreference(InMemoryKeyValueStore()) }
    ProvidePlayerBoard(preference, night = night, content = content)
}

package app.chesstier.ui.academy.tactics

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.ProvidePlayerBoard

/**
 * AC-TAB-12: screen tests wear the board the app gives the screen, the player's (default preference: Clássico), through the same
 * ProvidePlayerBoard that wraps every route in the app (the Corrida route does not use the tutor's board). Never render a screen without it.
 */
@Composable
internal fun AppPaper(night: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    val preference = remember { BoardPreference(InMemoryKeyValueStore()) }
    ProvidePlayerBoard(preference, night = night) { PaperBackground(content = content) }
}

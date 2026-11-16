package app.chesstier.navigation

import app.chesstier.journey.BoardPreference

/** First-run rules of the app shell (#346). */
object FirstRun {
    /** Stack the app opens with: [base], plus the welcome over it until the player has chosen a board once. */
    fun initialStack(base: BackStack, preference: BoardPreference): BackStack =
        if (base == BackStack() && preference.needsFirstChoice) base.push(Destination.Welcome) else base
}

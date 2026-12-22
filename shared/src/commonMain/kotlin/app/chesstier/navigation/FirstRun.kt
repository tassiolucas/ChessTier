package app.chesstier.navigation

import app.chesstier.journey.BoardPreference

/** First-run rules of the app shell (#346). */
object FirstRun {
    /** Stack the app opens with: [base], plus the welcome over it until the player has chosen a board once. */
    fun initialStack(base: BackStack, preference: BoardPreference, skipWelcome: Boolean = false): BackStack =
        if (base == BackStack() && preference.needsFirstChoice && !skipWelcome) base.push(Destination.Welcome) else base

    /** Back from the top of [stack]: leaving the welcome keeps the default board, so it is not shown again (#268). */
    fun back(stack: BackStack, preference: BoardPreference): BackStack {
        if (stack.current == Destination.Welcome) preference.select(preference.selected)
        return stack.back()
    }
}

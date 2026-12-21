package app.chesstier.navigation

/**
 * Immutable navigation state: the selected hub [tab] plus the full screens pushed over it.
 * Impossible states do not exist: there is always a tab, and screens can only be full screens.
 */
data class BackStack(
    val tab: Destination.Tab = Destination.Home,
    val screens: List<Destination.FullScreen> = emptyList(),
) {
    val current: Destination get() = screens.lastOrNull() ?: tab

    /** The bottom bar shows only while no full screen is open. */
    val showsBottomBar: Boolean get() = screens.isEmpty()

    /** True when back is consumed by the app; false at a tab root, where the system handles it. */
    val canGoBack: Boolean get() = screens.isNotEmpty() || tab != Destination.Home

    /** Switches tab. Ignored while a full screen is open (the bar is hidden then). */
    fun selectTab(target: Destination.Tab): BackStack = if (screens.isEmpty()) copy(tab = target) else this

    fun push(screen: Destination.FullScreen): BackStack =
        if (screens.lastOrNull() == screen) this else copy(screens = screens + screen)

    /** Swaps the top full screen for [screen] (back skips the replaced one); at the root it just pushes. */
    fun replaceTop(screen: Destination.FullScreen): BackStack = pop().push(screen)

    /**
     * Back from the free-play tab while it shows the match (#494): leaves for Home; the clock pauses with the tab.
     * Anywhere else it is this stack unchanged.
     */
    fun leaveFreePlay(): BackStack = if (screens.isEmpty() && tab == Destination.FreePlay) copy(tab = Destination.Home) else this

    /**
     * AC-JOG-07: a free match always lives on the "Jogo livre" tab (bottom bar visible), never as a full screen,
     * so leaving it is a tab change that pauses the clock instead of a pop that leaves it running.
     */
    fun showFreeMatchOnTab(): BackStack = copy(tab = Destination.FreePlay, screens = emptyList())

    /** AC-JOG-17: Voltar numa aba que não é a Início leva à Início, como a barra inferior; na Início ou com tela cheia, [pop]. */
    fun back(): BackStack = if (screens.isEmpty() && tab != Destination.Home) copy(tab = Destination.Home) else pop()

    /** Pops the top full screen; at the root returns this unchanged (see [canGoBack]). */
    fun pop(): BackStack = if (screens.isEmpty()) this else copy(screens = screens.dropLast(1))

    /** Compact form for saved instance state. */
    fun toKeys(): List<String> = listOf(tab.key) + screens.map { it.key }

    companion object {
        /** Rebuilds from [toKeys]; anything unknown falls back to the default (Home, no screens). */
        fun fromKeys(keys: List<String>): BackStack {
            val destinations = keys.map { Destination.fromKey(it) ?: return BackStack() }
            val tab = destinations.firstOrNull() as? Destination.Tab ?: return BackStack()
            val screens = destinations.drop(1).map { it as? Destination.FullScreen ?: return BackStack() }
            return BackStack(tab, screens)
        }
    }
}

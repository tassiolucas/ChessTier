package app.chesstier.navigation

/** Where the user is in the app. Hub tabs show the bottom bar; full screens hide it. */
sealed interface Destination {
    /** Stable, saveable identity. */
    val key: String

    /** A hub tab: the root of the back stack, reached from the bottom bar. */
    sealed interface Tab : Destination

    /** A full screen pushed on top of the current tab, with a back button and no bottom bar. */
    sealed interface FullScreen : Destination

    data object Home : Tab { override val key = "home" }
    data object Map : Tab { override val key = "map" }
    data object Trainings : Tab { override val key = "trainings" }
    data object Badges : Tab { override val key = "badges" }

    /** The current match screen. Provisional entry point until the new intro/match screens land. */
    data class Match(val opponentId: String? = null) : FullScreen {
        override val key = if (opponentId == null) "match" else "match:$opponentId"
    }

    /** Training with the floor character: five lessons that open the challenge. */
    data class Training(val opponentId: String) : FullScreen {
        init { require(opponentId.isNotBlank()) { "opponentId must not be blank" } }
        override val key = "training:$opponentId"
    }

    /** Provisional full screen for the existing lessons library, reachable from the match. */
    data object Lessons : FullScreen { override val key = "lessons" }

    /** Conquest screen shown after the first win of a floor challenge; its state lives in the facade. */
    data object BadgeEarned : FullScreen { override val key = "badge-earned" }

    companion object {
        val tabs: List<Tab> = listOf(Home, Map, Trainings, Badges)

        /** Inverse of [key]; null for anything unknown or malformed (saved state from another version). */
        fun fromKey(key: String): Destination? = when {
            key == "match" -> Match()
            key.startsWith("match:") -> key.removePrefix("match:").takeIf { it.isNotBlank() }?.let(::Match)
            key.startsWith("training:") -> key.removePrefix("training:").takeIf { it.isNotBlank() }?.let(::Training)
            key == "lessons" -> Lessons
            key == "badge-earned" -> BadgeEarned
            else -> tabs.firstOrNull { it.key == key }
        }
    }
}

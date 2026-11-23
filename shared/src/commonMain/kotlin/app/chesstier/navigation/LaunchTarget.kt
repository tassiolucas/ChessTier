package app.chesstier.navigation

/** Where a scripted launch starts: the stack, and whether the first-run welcome is skipped. */
data class LaunchRequest(val stack: BackStack, val skipWelcome: Boolean)

/**
 * Maps a scripted start point to a back stack. Pure logic; the entry point that feeds it
 * (deep link or intent extras) exists only in the debug build of the Android app.
 *
 * Targets: `home`, `lessons`, `lessons/1`, `free-play`, `academy`, `academy/<theme key>`, `review` (free training, #568).
 */
object LaunchTarget {
    private val themeKey = Regex("[A-Za-z0-9]+")

    fun resolve(target: String?): BackStack? {
        val parts = target?.split('/') ?: return null
        return when (parts.first()) {
            "home" -> BackStack().takeIf { parts.size == 1 }
            "lessons" -> when (parts.drop(1)) {
                emptyList<String>() -> BackStack(Destination.LessonsMap)
                listOf("1") -> BackStack(Destination.LessonsMap).push(Destination.IntroVideo("sarah"))
                else -> null
            }
            "review" -> BackStack().push(Destination.LessonReview).takeIf { parts.size == 1 }
            "free-play" -> BackStack(Destination.FreePlay).takeIf { parts.size == 1 }
            "academy" -> when (parts.size) {
                1 -> BackStack(Destination.Academy)
                2 -> parts[1].takeIf(themeKey::matches)?.let {
                    BackStack(Destination.Academy)
                        .push(Destination.AcademyTactics)
                        .push(Destination.AcademyTacticsPlay("theme:$it"))
                }
                else -> null
            }
            else -> null
        }
    }
}

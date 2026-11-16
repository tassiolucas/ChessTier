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
    /** The "Aulas" tab (was "Mapa"): the 12 floors. Saved state from before the renames holds the keys "map", "trainings" and "badges". */
    data object LessonsMap : Tab { override val key = "lessons-map" }
    /** The "Jogo livre" tab (was "Treino livre"). */
    data object FreePlay : Tab { override val key = "free-play" }
    /** The "Academia" tab: main screen of #301 (6b). */
    data object Academy : Tab { override val key = "academy" }
    /** The "Colecionáveis" tab (was "Insígnias"). */
    data object Collectibles : Tab { override val key = "collectibles" }

    /** The current match screen. Provisional entry point until the new intro/match screens land. */
    data class Match(val opponentId: String? = null) : FullScreen {
        override val key = if (opponentId == null) "match" else "match:$opponentId"
    }

    /** Training with the floor character: five lessons that open the challenge. */
    data class Training(val opponentId: String) : FullScreen {
        init { require(opponentId.isNotBlank()) { "opponentId must not be blank" } }
        override val key = "training:$opponentId"
    }

    /** Plays the exercise positions of one lesson of [opponentId]'s floor. */
    data class Lesson(val opponentId: String, val lessonId: String) : FullScreen {
        init { require(opponentId.isNotBlank() && lessonId.isNotBlank()) { "ids must not be blank" } }
        override val key = "lesson:$opponentId:$lessonId"
    }

    /** Provisional full screen for the existing lessons library, reachable from the match. */
    data object Lessons : FullScreen { override val key = "lessons" }

    /** Animated opponent intro; [rematch] opens straight on the final frame. */
    data class Intro(val opponentId: String, val rematch: Boolean = false, val startsLessons: Boolean = false) : FullScreen {
        override val key = when {
            startsLessons -> "intro:$opponentId:lessons"
            rematch -> "intro:$opponentId:rematch"
            else -> "intro:$opponentId"
        }
    }
    /** Full-screen presentation video of a tutor, shown once on the first tap on her card (#283). */
    data class IntroVideo(val tutorId: String, val replay: Boolean = false) : FullScreen {
        init { require(tutorId.isNotBlank()) { "tutorId must not be blank" } }
        override val key = if (replay) "intro-video:$tutorId$REPLAY_SUFFIX" else "intro-video:$tutorId"
    }

    /** The 15 lessons of the current tutor (board 5b). */
    data object TutorLessons : FullScreen { override val key = "tutor-lessons" }

    /** The 15 lessons of [tutorId] (floor 2 onwards); Sarah keeps [TutorLessons]. */
    data class TutorTrail(val tutorId: String) : FullScreen {
        init { require(tutorId.isNotBlank() && ':' !in tutorId) { "invalid tutor id: $tutorId" } }
        override val key = "tutor-trail:$tutorId"
    }

    /** Plays the puzzle lesson [number] (1-based) of [tutorId] (Sarah by default). */
    data class PlayLesson(val number: Int, val tutorId: String = "sarah") : FullScreen {
        init {
            require(number > 0) { "lesson number must be positive" }
            require(tutorId.isNotBlank() && ':' !in tutorId) { "invalid tutor id: $tutorId" }
        }
        override val key = if (tutorId == "sarah") "play-lesson:$number" else "play-lesson:$tutorId:$number"
    }

    /** Spaced review of the puzzle themes met in the lessons (7b); [concept] null = every due position. */
    data class FreePlayReview(val concept: app.chesstier.insight.Concept? = null) : FullScreen {
        override val key = if (concept == null) "free-play-review" else "free-play-review:${concept.name}"
    }

    /** Academy > Táticas (6e): themes, daily puzzle and the Woodpecker cycle (#304). */
    data object AcademyTactics : FullScreen { override val key = "academy-tactics" }

    /** A tactics session; [mode] is `theme:<lichessKey>`, `daily` or `cycle`. */
    data class AcademyTacticsPlay(val mode: String) : FullScreen {
        init { require(mode.isNotBlank()) { "mode must not be blank" } }
        override val key = "academy-tactics:$mode"
    }

    /** Board picker (design 2k), reached from the match options. */
    data object BoardPicker : FullScreen { override val key = "board-picker" }

    /** Opens one study area of the Academia ([areaId] is an `AcademyAreaId.key`); unknown or unfinished areas show "Em breve". */
    data class AcademyArea(val areaId: String, val itemId: String? = null) : FullScreen {
        init { require(areaId.isNotBlank() && itemId?.isNotBlank() != false) { "ids must not be blank" } }
        override val key = if (itemId == null) "academy-area:$areaId" else "academy-area:$areaId:$itemId"
    }

    /** Free match preparation (#269): engine, Elo, colour, board and clock. */
    data object FreeSetup : FullScreen { override val key = "free-setup" }

    /** Board picker of the first "Jogar" on trail stop [stop]; confirming enters it. The stop lives in the stack, so any back drops it. */
    data class FirstBoardChoice(val stop: Int) : FullScreen {
        init { require(stop > 0) { "stop number must be positive" } }
        override val key = "first-board-choice:$stop"
    }

    /** Academy > Aberturas list (board 6c, #303). */
    data object OpeningsList : FullScreen { override val key = "academy-openings" }

    /** Academy > Aberturas ficha of opening [id] (board 6d, #303). */
    data class OpeningFicha(val id: String) : FullScreen {
        init { require(id.isNotBlank()) { "id must not be blank" } }
        override val key = "academy-opening:$id"
    }

    /** "Treinar a linha" of opening [id] (#303). */
    data class OpeningTrain(val id: String) : FullScreen {
        init { require(id.isNotBlank()) { "id must not be blank" } }
        override val key = "academy-opening-train:$id"
    }

    /** Conquest screen shown after the first win of a floor challenge; its state lives in the facade. */
    data object BadgeEarned : FullScreen { override val key = "badge-earned" }

    companion object {
        val tabs: List<Tab> = listOf(Home, FreePlay, LessonsMap, Academy, Collectibles)

        /** Screen a card of the Academia hub opens. */
        fun forArea(id: app.chesstier.academy.AcademyAreaId): FullScreen = when (id) {
            app.chesstier.academy.AcademyAreaId.OPENINGS -> OpeningsList
            app.chesstier.academy.AcademyAreaId.TACTICS -> AcademyTactics
            else -> AcademyArea(id.key)
        }

        /** Screen "Continuar de onde parou" reopens; null when the saved point is not understood (stale save). */
        fun forResume(resume: app.chesstier.academy.AcademyResume): FullScreen? = when (app.chesstier.academy.AcademyAreaId.fromKey(resume.areaKey)) {
            app.chesstier.academy.AcademyAreaId.OPENINGS -> OpeningFicha(resume.itemId)
            app.chesstier.academy.AcademyAreaId.TACTICS -> AcademyTacticsPlay(resume.itemId)
            null -> null
            else -> AcademyArea(resume.areaKey, resume.itemId)
        }

        private fun parsePlayLesson(rest: String): PlayLesson? {
            val parts = rest.split(":")
            val number = parts.last().toIntOrNull()?.takeIf { it > 0 } ?: return null
            return when (parts.size) {
                1 -> PlayLesson(number)
                2 -> parts[0].takeIf { it.isNotBlank() }?.let { PlayLesson(number, it) }
                else -> null
            }
        }

        private fun parseIntro(key: String): Intro? {
            val parts = key.removePrefix("intro:").split(":")
            val id = parts.first().takeIf { it.isNotBlank() } ?: return null
            return when (parts.drop(1)) {
                emptyList<String>() -> Intro(id)
                listOf("rematch") -> Intro(id, rematch = true)
                listOf("lessons") -> Intro(id, startsLessons = true)
                else -> null
            }
        }

        private const val REPLAY_SUFFIX = ":replay"

        private fun parseIntroVideo(key: String): IntroVideo? {
            val replay = key.endsWith(REPLAY_SUFFIX)
            val tutorId = key.removePrefix("intro-video:").removeSuffix(if (replay) REPLAY_SUFFIX else "")
            return tutorId.takeIf { it.isNotBlank() }?.let { IntroVideo(it, replay) }
        }

        private fun parseLesson(key: String): Lesson? {
            val parts = key.removePrefix("lesson:").split(":")
            if (parts.size != 2 || parts.any { it.isBlank() }) return null
            return Lesson(parts[0], parts[1])
        }

        private fun parseAcademyArea(key: String): AcademyArea? {
            val parts = key.removePrefix("academy-area:").split(":", limit = 2)
            if (parts.any { it.isBlank() }) return null
            return AcademyArea(parts[0], parts.getOrNull(1))
        }

        /** Inverse of [key]; null for anything unknown or malformed (saved state from another version). */
        fun fromKey(key: String): Destination? = when {
            key == "map" -> LessonsMap
            key == "trainings" -> FreePlay
            key == "badges" -> Collectibles
            key == "match" -> Match()
            key.startsWith("match:") -> key.removePrefix("match:").takeIf { it.isNotBlank() }?.let(::Match)
            key.startsWith("intro:") -> parseIntro(key)
            key.startsWith("training:") -> key.removePrefix("training:").takeIf { it.isNotBlank() }?.let(::Training)
            key.startsWith("lesson:") -> parseLesson(key)
            key.startsWith("intro-video:") -> parseIntroVideo(key)
            key == "free-play-review" -> FreePlayReview()
            key.startsWith("free-play-review:") -> app.chesstier.insight.Concept.entries
                .firstOrNull { it.name == key.removePrefix("free-play-review:") }?.let(::FreePlayReview)
            key == "academy-tactics" -> AcademyTactics
            key.startsWith("academy-tactics:") -> key.removePrefix("academy-tactics:").takeIf { it.isNotBlank() }?.let(::AcademyTacticsPlay)
            key == "lessons" -> Lessons
            key == "badge-earned" -> BadgeEarned
            key == "tutor-lessons" || key == "trail" -> TutorLessons
            key == "board-picker" -> BoardPicker
            key == "free-setup" -> FreeSetup
            key.startsWith("first-board-choice:") -> key.removePrefix("first-board-choice:").toIntOrNull()?.takeIf { it > 0 }?.let(::FirstBoardChoice)
            key.startsWith("academy-area:") -> parseAcademyArea(key)
            key == "academy-openings" -> OpeningsList
            key.startsWith("academy-opening:") -> key.removePrefix("academy-opening:").takeIf { it.isNotBlank() }?.let(::OpeningFicha)
            key.startsWith("academy-opening-train:") -> key.removePrefix("academy-opening-train:").takeIf { it.isNotBlank() }?.let(::OpeningTrain)
            key.startsWith("tutor-trail:") -> key.removePrefix("tutor-trail:").takeIf { it.isNotBlank() && ':' !in it }?.let(::TutorTrail)
            key.startsWith("play-lesson:") -> parsePlayLesson(key.removePrefix("play-lesson:"))
            key.startsWith("trail-stop:") -> key.removePrefix("trail-stop:").toIntOrNull()?.takeIf { it > 0 }?.let(::PlayLesson)
            else -> tabs.firstOrNull { it.key == key }
        }
    }
}

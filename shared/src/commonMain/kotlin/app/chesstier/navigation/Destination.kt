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

    /** "Primeiros passos" (#527): the tutorial that opens the game, outside the 15 lessons. */
    data object FirstSteps : FullScreen { override val key = "first-steps" }

    /** Plays the puzzle lesson [number] (1-based) of [tutorId] (Sarah by default). */
    data class PlayLesson(val number: Int, val tutorId: String = "sarah") : FullScreen {
        init {
            require(number > 0) { "lesson number must be positive" }
            require(tutorId.isNotBlank() && ':' !in tutorId) { "invalid tutor id: $tutorId" }
        }
        override val key = if (tutorId == "sarah") "play-lesson:$number" else "play-lesson:$tutorId:$number"
    }

    /** Treino livre: review of the player's own mistakes in spaced repetition (#569; was a random lesson review, #355). */
    data object LessonReview : FullScreen { override val key = "lesson-review" }
    /** Treino de hoje (#951, AC-TRE-19): a sessão em passos; abre a revisão, o puzzle do dia e a lição do andar. */
    data object TodayWorkout : FullScreen { override val key = "today-workout" }
    /** Passo "revisão" do Treino de hoje: a revisão de erros que termina ao acertar uma posição. */
    data object TodayReview : FullScreen { override val key = "today-review" }

    /** Academy > Táticas (6e): themes, daily puzzle and the Woodpecker cycle (#304). */
    data object AcademyTactics : FullScreen { override val key = "academy-tactics" }

    /** A tactics session; [mode] is `theme:<lichessKey>`, `daily` or `cycle`. */
    data class AcademyTacticsPlay(val mode: String) : FullScreen {
        init { require(mode.isNotBlank()) { "mode must not be blank" } }
        override val key = "academy-tactics:$mode"
    }

    /** Board picker (design 2k), reached from the match options. */
    data object BoardPicker : FullScreen { override val key = "board-picker" }

    /** Ajustes > "Ajuda e documentação" (#695, AC-LAY-15): sources, credits and how the tutors teach. */
    data object Help : FullScreen { override val key = "help" }

    /** Colecionáveis > Tabuleiros dos tutores (#495): a real screen, so the system back returns to the grid. */
    data object TutorBoards : FullScreen { override val key = "tutor-boards" }

    /** Colecionáveis > Vídeos (#532, AC-TAB-07): a real screen, so the system back returns to Colecionáveis. */
    data object TutorVideos : FullScreen { override val key = "tutor-videos" }

    /** Opens one study area of the Academia ([areaId] is an `AcademyAreaId.key`); unknown or unfinished areas show "Em breve". [direct]: the lesson [itemId] was opened from another list (the Treino livre), so Back returns there in one step instead of stopping on the area list first (#467). */
    data class AcademyArea(val areaId: String, val itemId: String? = null, val direct: Boolean = false) : FullScreen {
        init { require(areaId.isNotBlank() && itemId?.isNotBlank() != false) { "ids must not be blank" } }
        override val key = if (itemId == null) "academy-area:$areaId" else "academy-area:$areaId:$itemId" + if (direct) ":direct" else ""
    }

    /** Meu progresso (#60): the 4 tracks of the knowledge tree and the state of each node. */
    data object Progress : FullScreen { override val key = "progress" }

    /** Free match preparation (#269): engine, Elo, colour, board and clock. */
    data object FreeSetup : FullScreen { override val key = "free-setup" }

    /** First-run welcome (#346): greets the player and asks for the board used everywhere but the tutor exam. */
    data object Welcome : FullScreen { override val key = "welcome" }

    /** Academy > Aberturas list (board 6c, #303). */
    data object OpeningsList : FullScreen { override val key = "academy-openings" }

    /** Academy > Aberturas ficha of opening [id] (board 6d, #303). */
    data class OpeningFicha(val id: String) : FullScreen {
        init { require(id.isNotBlank()) { "id must not be blank" } }
        override val key = "academy-opening:$id"
    }

    /** "Treinar a linha" of opening [id] (#303); [lineId] is the variant or trap of its pack to train (#467), null = the main line. */
    data class OpeningTrain(val id: String, val lineId: String? = null) : FullScreen {
        init {
            require(id.isNotBlank()) { "id must not be blank" }
            require(lineId == null || lineId.isNotBlank()) { "lineId must not be blank" }
        }
        override val key = if (lineId == null) "academy-opening-train:$id" else "academy-opening-train:$id/$lineId"
    }

    /** Histórico de partidas (AC-PAR-06): every finished game, with the numbers of the header and a filter by result. */
    data object MatchHistory : FullScreen { override val key = "match-history" }

    /** One game of the history stepped through move by move (AC-PAR-07); [recordId] is the saved game's id. */
    data class MatchReplay(val recordId: String) : FullScreen {
        init { require(recordId.isNotBlank()) { "recordId must not be blank" } }
        override val key = "match-replay:$recordId"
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

        private fun parseOpeningTrain(rest: String): OpeningTrain? {
            val id = rest.substringBefore('/').takeIf { it.isNotBlank() } ?: return null
            if ('/' !in rest) return OpeningTrain(id)
            return rest.substringAfter('/').takeIf { it.isNotBlank() }?.let { OpeningTrain(id, it) }
        }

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
            val rest = parts.getOrNull(1)
            val direct = rest?.endsWith(":direct") == true
            return AcademyArea(parts[0], rest?.removeSuffix(":direct")?.takeIf { it.isNotBlank() } ?: if (direct) return null else rest, direct)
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
            key == "lesson-review" -> LessonReview
            key == "today-workout" -> TodayWorkout
            key == "today-review" -> TodayReview
            key == "academy-tactics" -> AcademyTactics
            key.startsWith("academy-tactics:") -> key.removePrefix("academy-tactics:").takeIf { it.isNotBlank() }?.let(::AcademyTacticsPlay)
            key == "lessons" -> Lessons
            key == "badge-earned" -> BadgeEarned
            key == "tutor-lessons" || key == "trail" -> TutorLessons
            key == "first-steps" -> FirstSteps
            key == "board-picker" -> BoardPicker
            key == "tutor-boards" -> TutorBoards
            key == "tutor-videos" -> TutorVideos
            key == "help" -> Help
            key == "welcome" -> Welcome
            key == "free-setup" -> FreeSetup
            key == "progress" -> Progress
            key == "match-history" -> MatchHistory
            key.startsWith("match-replay:") -> key.removePrefix("match-replay:").takeIf { it.isNotBlank() }?.let(::MatchReplay)
            key.startsWith("academy-area:") -> parseAcademyArea(key)
            key == "academy-openings" -> OpeningsList
            key.startsWith("academy-opening:") -> key.removePrefix("academy-opening:").takeIf { it.isNotBlank() }?.let(::OpeningFicha)
            key.startsWith("academy-opening-train:") -> parseOpeningTrain(key.removePrefix("academy-opening-train:"))
            key.startsWith("tutor-trail:") -> key.removePrefix("tutor-trail:").takeIf { it.isNotBlank() && ':' !in it }?.let(::TutorTrail)
            key.startsWith("play-lesson:") -> parsePlayLesson(key.removePrefix("play-lesson:"))
            key.startsWith("trail-stop:") -> key.removePrefix("trail-stop:").toIntOrNull()?.takeIf { it > 0 }?.let(::PlayLesson)
            else -> tabs.firstOrNull { it.key == key }
        }
    }
}

/** Screens that take the whole display: no app bar, system bars hidden (#397). */
val Destination.immersive: Boolean get() = this is Destination.IntroVideo

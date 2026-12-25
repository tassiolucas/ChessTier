package app.chesstier.navigation

import app.chesstier.academy.AcademyAreaId
import app.chesstier.journey.Roster

/** Where a scripted launch starts: the stack, and whether the first-run welcome is skipped. */
data class LaunchRequest(
    val stack: BackStack,
    val skipWelcome: Boolean,
    /** What the app does once up (starts a match, opens the review); null = just show [stack]. */
    val action: LaunchAction? = null,
)

/** A scripted start that needs the facade (a match to begin, a review to open), not only a back stack. */
sealed interface LaunchAction {
    /** Begins the game stop [number] of Sarah's trail and shows the match; [fen] (debug) replaces the stop's start position. */
    data class StartTrailMatch(val number: Int, val fen: String? = null) : LaunchAction

    /** Begins a free match with [setup] and shows it; [speech] (debug `fala=`) then forces a coach line or the teaching panel. */
    data class StartFreeMatch(
        val setup: app.chesstier.game.FreeMatchSetup,
        val speech: app.chesstier.qa.DebugFreeSpeech? = null,
    ) : LaunchAction

    /** Opens the review of the last saved game. */
    data object OpenLastReview : LaunchAction

    /** Solves the first position of the puzzle stop on screen (`puzzle/<N>?solve=1`), so the script reaches "Próxima posição". */
    data object SolvePuzzle : LaunchAction

    /** Like [SolvePuzzle] (`puzzle/<N>?solve=1&fala=longa`), and once solved the coach says a known LONG line (several clips) so a tap on "Próxima posição" always lands on a speech in progress (AC-VOZ-05). */
    data object SolvePuzzleLongSpeech : LaunchAction

    /** `challenge?floor=N` (debug, AC-DEV-05): goes straight to the tutor challenge match of [floor], whose card the seed left open. */
    data class OpenChallenge(val floor: Int) : LaunchAction {
        init { require(floor in 1..app.chesstier.journey.Roster.FLOORS) { "invalid challenge floor: $floor" } }

        /** The tutor of that floor: the opponent of the match. */
        val opponent: app.chesstier.journey.Opponent get() = app.chesstier.journey.Roster.forFloor(floor)!!
    }

    /** `lessons/trail?scroll=top|bottom` (debug): the list of 15 lessons opens at that [end] instead of at the next lesson. */
    data class ScrollLessons(val end: app.chesstier.qa.DebugListScroll) : LaunchAction
}

/**
 * Maps a scripted start point to a back stack. Pure logic; the entry point that feeds it
 * (deep link or intent extras) exists only in the debug build of the Android app.
 *
 * Targets (the QA map `docs/qa/mapa-de-telas.json` lists the ones each screen uses; keep both in step):
 * `home`, `help`, `lessons`, `lessons/1`, `lessons/trail`, `lessons/trail/<tutor id>`, `lessons/first-steps`,
 * `free-play`, `free-play/setup`, `free-play/review`, `collectibles`, `collectibles/boards`, `collectibles/videos`,
 * `academy`, `academy/tactics`, `academy/openings`, `academy/area/<middlegame|endgames>`,
 * `academy/daily`, `academy/cycle`, `academy/rush` (corrida de puzzles, AC-TRE-31), `academy/<theme key>`, `progress` (Meu progresso, #60), `history` and `history/<game id>` (Histórico de partidas, AC-PAR-06/07),
 * `review` (free training, #568), `lesson/<N>` and `puzzle/<N>` (puzzle stop N of Sarah's trail, straight in; `solve=1` also plays the right moves of its first position),
 * `lesson-match/<N>` (game stop N; `fen=` starts it from that position, `fen=startpos` from the initial one, debug), `free-match` (free match, set up by the caller), `review/last` (last saved game).
 * The last three also need a [LaunchAction], see [action].
 */
object LaunchTarget {
    private val themeKey = Regex("[A-Za-z0-9]+")

    /** Debug `fen=` value standing for the initial position. */
    private const val START_POSITION = "startpos"

    /** Host of the debug deep link `challenge?floor=N` (AC-DEV-05). */
    const val CHALLENGE_HOST = "challenge"

    /**
     * The scripted start of `challenge?floor=N`: the Aulas tab under the tutor challenge match of floor N (1..12).
     * Null when `floor` is missing or not a floor, so a typo opens nothing instead of the wrong tutor.
     * The seed that opens the card is the debug seed's `forChallenge`.
     */
    fun challenge(params: Map<String, String>): LaunchRequest? {
        val floor = params["floor"]?.toIntOrNull()?.takeIf { it in 1..app.chesstier.journey.Roster.FLOORS } ?: return null
        return LaunchRequest(BackStack(Destination.LessonsMap), skipWelcome = true, action = LaunchAction.OpenChallenge(floor))
    }

    fun resolve(target: String?): BackStack? {
        val parts = target?.split('/') ?: return null
        return when (parts.first()) {
            "home" -> BackStack().takeIf { parts.size == 1 }
            "today" -> BackStack().push(Destination.TodayWorkout).takeIf { parts.size == 1 }
            "lessons" -> lessons(parts.drop(1))
            "free-play" -> when (parts.drop(1)) {
                emptyList<String>() -> BackStack(Destination.FreePlay)
                listOf("setup") -> BackStack(Destination.FreePlay).push(Destination.FreeSetup)
                listOf("review") -> BackStack(Destination.FreePlay).push(Destination.LessonReview)
                else -> null
            }
            "review" -> when (parts.drop(1)) {
                emptyList<String>() -> BackStack().push(Destination.LessonReview)
                listOf("last") -> BackStack()
                else -> null
            }
            "lesson", "puzzle" -> stop(parts, puzzle = true)?.let { BackStack(Destination.LessonsMap).push(Destination.PlayLesson(it.number)) }
            "lesson-match" -> stop(parts, puzzle = false)?.let { BackStack(Destination.LessonsMap) }
            "free-match" -> BackStack(Destination.FreePlay).takeIf { parts.size == 1 }
            "collectibles" -> when (parts.drop(1)) {
                emptyList<String>() -> BackStack(Destination.Collectibles)
                listOf("boards") -> BackStack(Destination.Collectibles).push(Destination.TutorBoards)
                listOf("videos") -> BackStack(Destination.Collectibles).push(Destination.TutorVideos)
                else -> null
            }
            "academy" -> academy(parts.drop(1))
            "help" -> BackStack().push(Destination.Help).takeIf { parts.size == 1 }
            "progress" -> BackStack().push(Destination.Progress).takeIf { parts.size == 1 }
            // AC-PAR-06/07: the history, or one of its games (the id of the saved record) opened over it.
            "history" -> when (parts.size) {
                1 -> BackStack().push(Destination.MatchHistory)
                2 -> parts[1].takeIf { it.isNotBlank() }?.let { BackStack().push(Destination.MatchHistory).push(Destination.MatchReplay(it)) }
                else -> null
            }
            else -> null
        }
    }

    /** The action [target] needs once the app is up, built from [freeMatch] for `free-match`; null when it only needs the stack. */
    fun action(target: String?, freeMatch: app.chesstier.game.FreeMatchSetup? = null, solve: Boolean = false, fen: String? = null, speech: app.chesstier.qa.DebugFreeSpeech? = null, scroll: app.chesstier.qa.DebugListScroll? = null): LaunchAction? {
        val parts = target?.split('/') ?: return null
        return when {
            solve && parts.first() in setOf("puzzle", "lesson") && stop(parts, puzzle = true) != null ->
                if (speech == app.chesstier.qa.DebugFreeSpeech.LONG) LaunchAction.SolvePuzzleLongSpeech else LaunchAction.SolvePuzzle
            scroll != null && parts == listOf("lessons", "trail") -> LaunchAction.ScrollLessons(scroll)
            parts == listOf("review", "last") -> LaunchAction.OpenLastReview
            parts == listOf("free-match") -> freeMatch?.let { LaunchAction.StartFreeMatch(it, speech) }
            parts.first() == "lesson-match" -> {
                // `fen=startpos` (UCI's word for the initial position) is a normal game from move 1, even on the short-game stops.
                val start = fen?.let { if (it == START_POSITION) app.chesstier.chess.ChessGame.STARTING_FEN else it }
                // A `fen` that does not parse is no launch at all, like a bad free-match setup.
                if (start != null && runCatching { app.chesstier.chess.ChessGame.fromFen(start) }.isFailure) null
                else stop(parts, puzzle = false)?.let { LaunchAction.StartTrailMatch(it.number, start) }
            }
            else -> null
        }
    }

    /** Stop `<N>` of Sarah's trail in `<kind>/<N>`; [puzzle] says which kind of stop the target accepts. */
    private fun stop(parts: List<String>, puzzle: Boolean): app.chesstier.lessons.Lesson? {
        if (parts.size != 2) return null
        val stop = parts[1].toIntOrNull()?.let { app.chesstier.lessons.TutorLessons.SARAH.lessons.getOrNull(it - 1) } ?: return null
        val isPuzzle = stop.kind is app.chesstier.lessons.LessonFormat.Puzzles
        return stop.takeIf { isPuzzle == puzzle }
    }

    private fun lessons(rest: List<String>): BackStack? {
        val base = BackStack(Destination.LessonsMap)
        return when {
            rest.isEmpty() -> base
            rest == listOf("1") -> base.push(Destination.IntroVideo("sarah"))
            // Like the real navigation: Primeiros passos opens from the 15 lessons list, and Back returns to it.
            rest == listOf("first-steps") -> base.push(Destination.TutorLessons).push(Destination.FirstSteps)
            rest == listOf("trail") -> base.push(Destination.TutorLessons)
            rest.size == 2 && rest[0] == "trail" ->
                Roster.byId(rest[1])?.takeIf { it.id != "sarah" }?.let { base.push(Destination.TutorTrail(it.id)) }
            else -> null
        }
    }

    private fun academy(rest: List<String>): BackStack? {
        val base = BackStack(Destination.Academy)
        return when {
            rest.isEmpty() -> base
            rest == listOf("tactics") -> base.push(Destination.AcademyTactics)
            rest == listOf("openings") -> base.push(Destination.OpeningsList)
            rest == listOf("daily") || rest == listOf("cycle") ->
                base.push(Destination.AcademyTactics).push(Destination.AcademyTacticsPlay(rest[0]))
            rest.size == 2 && rest[0] == "area" ->
                AcademyAreaId.fromKey(rest[1])
                    ?.takeIf { it != AcademyAreaId.OPENINGS && it != AcademyAreaId.TACTICS }
                    ?.let { base.push(Destination.AcademyArea(it.key)) }
            rest.size == 1 && rest[0] in RESERVED -> null
            rest.size == 1 -> rest[0].takeIf(themeKey::matches)?.let {
                base.push(Destination.AcademyTactics).push(Destination.AcademyTacticsPlay("theme:$it"))
            }
            else -> null
        }
    }

    /** First path segments of `academy/...` that are not a tactics theme key. */
    private val RESERVED = setOf("tactics", "openings", "area", "daily", "cycle")
}

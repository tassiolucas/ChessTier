package app.chesstier.home

import app.chesstier.data.GameRecord
import app.chesstier.data.PlayerProfile
import app.chesstier.data.playerScore
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.LESSONS_PER_FLOOR
import app.chesstier.journey.Opponent
import app.chesstier.journey.Roster
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress

/** Chapter card: the opponent of the current floor and how far the training goes. */
data class ChapterState(val opponent: Opponent, val lessonsDone: Int, val challengeOpen: Boolean) {
    /** Lesson shown as "lição N de 5": the one in progress, capped at the last. */
    val currentLesson: Int get() = (lessonsDone + 1).coerceAtMost(LESSONS_PER_FLOOR)
}

/** One of the 12 insignia slots, in floor order. */
sealed interface BadgeSlot {
    data class Earned(val opponentId: String) : BadgeSlot
    data object InPlay : BadgeSlot
    data object Locked : BadgeSlot
}

/** Floors whose lessons are open, and how many of them are under way. */
data class TrainingsSummary(val opponentNames: List<String>, val inProgress: Int)

/**
 * What the main button of Início does (AC-LAY-17, AC-AUL-49). It follows the tutor of the floor the player is on:
 * the next lesson, then the challenge once the 15 lessons are done, whoever the tutor is.
 */
sealed interface LessonCta {
    /** A new profile: the lessons were never entered. */
    data object Start : LessonCta

    /** The next lesson ([number], 1-based) of [tutor]. */
    data class Continue(val tutor: Opponent, val number: Int) : LessonCta

    /** Every lesson of [tutor] is done: the challenge is what is left on this floor. */
    data class Challenge(val tutor: Opponent) : LessonCta

    /** The twelve floors are won (AC-AUL-51): the journey is over and stays open to be replayed. */
    data object JourneyDone : LessonCta
}

enum class LastGameOutcome { Win, Draw, Loss }

/** [opponentName] is null for games saved without a journey opponent. */
data class LastGame(val outcome: LastGameOutcome, val moves: Int, val opponentName: String? = null)

/** Everything the Início hub shows, derived without Compose. Missions are absent: the domain does not exist yet. */
data class HomeUiState(
    val playerName: String,
    val elo: Int,
    val chapter: ChapterState,
    val badges: List<BadgeSlot>,
    val trainings: TrainingsSummary,
    val lastGame: LastGame?,
    /** TutorLessons stop shown as "Parada n de 15" and how many are done. */
    val trailStop: Int = 1,
    val trailDone: Int = 0,
    /** False while the chapter character is still "???". */
    val chapterRevealed: Boolean = true,
    /** Tank of the Elo inside the current tutor's band. */
    val meter: app.chesstier.journey.EloMeter = app.chesstier.journey.EloMeter(0, 0, 400),
    /** Lesson stops done plus positions solved in the stop in progress: any value above zero means the person has practised. */
    val puzzlesSolved: Int = 0,
    /** True once the person has been through the tutor's intro video, i.e. entered the lessons. */
    val lessonsEntered: Boolean = false,
    /** Mistakes still to learn in the Treino livre (#569). */
    val mistakesPending: Int = 0,
    /** The main button (AC-AUL-49). */
    val lessonCta: LessonCta = LessonCta.Start,
) {
    /** "Revisar partidas" needs a game to review. */
    val showReview: Boolean get() = lastGame != null
    /** "Treino livre" reviews the player's mistakes (#569); it shows once there is practice or a mistake on record. */
    val showTraining: Boolean get() = puzzlesSolved > 0 || mistakesPending > 0
    /** The tutor card appears only after the first entry into the lessons. */
    val showTutorCard: Boolean get() = lessonsEntered || trailDone > 0 || puzzlesSolved > 0

    /** "Tier" is the number of the current floor. */
    val tier: Int get() = chapter.opponent.floor
    val earnedCount: Int get() = badges.count { it is BadgeSlot.Earned }

    companion object {
        /**
         * [trail] is Sarah's progress (it tells whether the person ever practised). [floorTrail] is the progress with the tutor of the
         * current floor from floor 2 on (AC-AUL-49); null means [trail] is that progress, as on floor 1.
         */
        fun from(
            profile: PlayerProfile, journey: JourneyProgress, lastGame: GameRecord?, trail: LessonProgress = LessonProgress(),
            lessonsEntered: Boolean = false, mistakesPending: Int = 0, floorTrail: LessonProgress? = null,
        ): HomeUiState {
            val floor = journey.currentFloor
            val opponent = checkNotNull(Roster.forFloor(floor)) { "no opponent for floor $floor" }
            val progress = journey.floor(floor)
            val meter = app.chesstier.journey.EloRules.meter(profile.estimatedRating, journey)
            val shown = floorTrail ?: trail
            // Whoever reached floor 2 beat Sarah: the lessons were entered and practised, whatever the new tutor's trail says.
            val entered = lessonsEntered || floor > 1
            val practised = trail.completed + trail.positionsSolved + (floorTrail?.let { it.completed + it.positionsSolved } ?: 0)
            val cta = when {
                journey.floors.all { it == FloorProgress.Won } -> LessonCta.JourneyDone
                shown.completed >= TutorLessons.STOPS -> LessonCta.Challenge(opponent)
                entered || practised > 0 -> LessonCta.Continue(opponent, shown.completed + 1)
                else -> LessonCta.Start
            }
            return HomeUiState(
                playerName = app.chesstier.data.effectiveName(profile.name),
                elo = meter.elo,
                chapter = ChapterState(opponent, progress.lessonsDone(), progress is FloorProgress.ChallengeOpen),
                badges = badgeSlots(journey),
                trainings = trainingsSummary(journey),
                lastGame = lastGame?.let(::lastGameOf),
                trailStop = shown.completed.plus(1).coerceAtMost(TutorLessons.STOPS),
                trailDone = shown.completed,
                puzzlesSolved = practised,
                lessonsEntered = entered,
                mistakesPending = mistakesPending,
                lessonCta = cta,
                chapterRevealed = (progress ?: FloorProgress.Locked) != FloorProgress.Locked,
                meter = meter,
            )
        }

        private fun FloorProgress?.lessonsDone(): Int = when (this) {
            is FloorProgress.Training -> lessonsDone
            is FloorProgress.ChallengeOpen -> lessonsDone
            FloorProgress.Won -> LESSONS_PER_FLOOR
            FloorProgress.Locked, FloorProgress.Unlocked, null -> 0
        }

        private fun badgeSlots(journey: JourneyProgress): List<BadgeSlot> = Roster.all.map { opponent ->
            when {
                journey.floor(opponent.floor) == FloorProgress.Won -> BadgeSlot.Earned(opponent.id)
                opponent.floor == journey.currentFloor -> BadgeSlot.InPlay
                else -> BadgeSlot.Locked
            }
        }

        private fun trainingsSummary(journey: JourneyProgress): TrainingsSummary {
            val open = Roster.all.filter { journey.floor(it.floor) != FloorProgress.Locked }
            val underWay = open.count {
                val progress = journey.floor(it.floor)
                progress is FloorProgress.Training || progress is FloorProgress.ChallengeOpen
            }
            return TrainingsSummary(open.map { it.name }, underWay)
        }

        private fun lastGameOf(record: GameRecord): LastGame? {
            val outcome = when (playerScore(record.result, record.userColor)) {
                1.0 -> LastGameOutcome.Win
                0.5 -> LastGameOutcome.Draw
                0.0 -> LastGameOutcome.Loss
                else -> return null
            }
            return LastGame(outcome, fullMoves(record.pgn), record.opponentId?.let { Roster.byId(it)?.name })
        }

        /** Full moves of a PGN movetext: plies are the tokens that are neither move numbers nor the result. */
        internal fun fullMoves(pgn: String): Int {
            val movetext = pgn.substringAfterLast("]\n", pgn).trim()
            val plies = movetext.split(Regex("\\s+")).count {
                it.isNotEmpty() && !it.endsWith(".") && it !in RESULTS
            }
            return (plies + 1) / 2
        }

        private val RESULTS = setOf("1-0", "0-1", "1/2-1/2", "*")
    }
}

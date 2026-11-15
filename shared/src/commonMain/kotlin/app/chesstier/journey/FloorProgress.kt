package app.chesstier.journey

import kotlinx.serialization.Serializable

const val LESSONS_PER_FLOOR = 5
const val LESSONS_TO_OPEN_CHALLENGE = 4

/**
 * State of one floor: Locked -> Unlocked -> Training(n) -> ChallengeOpen(n) -> Won.
 * Illegal combinations (e.g. Training with 4 lessons) fail at construction, so they cannot be decoded either.
 * Transitions return null when invalid.
 */
@Serializable
sealed interface FloorProgress {
    @Serializable
    data object Locked : FloorProgress

    @Serializable
    data object Unlocked : FloorProgress

    @Serializable
    data class Training(val lessonsDone: Int) : FloorProgress {
        init { require(lessonsDone in 1 until LESSONS_TO_OPEN_CHALLENGE) { "invalid training lessons: $lessonsDone" } }
    }

    @Serializable
    data class ChallengeOpen(val lessonsDone: Int) : FloorProgress {
        init { require(lessonsDone in LESSONS_TO_OPEN_CHALLENGE..LESSONS_PER_FLOOR) { "invalid challenge lessons: $lessonsDone" } }
    }

    @Serializable
    data object Won : FloorProgress
}

fun FloorProgress.unlock(): FloorProgress? = if (this == FloorProgress.Locked) FloorProgress.Unlocked else null

/** Training never touches Elo. 4 of 5 lessons open the challenge; lessons keep counting up to 5. */
fun FloorProgress.completeLesson(): FloorProgress? = when (this) {
    FloorProgress.Unlocked -> FloorProgress.Training(1)
    is FloorProgress.Training ->
        if (lessonsDone + 1 >= LESSONS_TO_OPEN_CHALLENGE) FloorProgress.ChallengeOpen(lessonsDone + 1)
        else FloorProgress.Training(lessonsDone + 1)
    is FloorProgress.ChallengeOpen ->
        if (lessonsDone < LESSONS_PER_FLOOR) FloorProgress.ChallengeOpen(lessonsDone + 1) else null
    FloorProgress.Locked, FloorProgress.Won -> null
}

/** Win closes the floor; a loss keeps the challenge open. Only valid while the challenge is open. */
fun FloorProgress.finishChallenge(won: Boolean): FloorProgress? =
    if (this is FloorProgress.ChallengeOpen) (if (won) FloorProgress.Won else this) else null

/** Exam day: 15 tutor lessons replace the 4-of-5 counter, so any reachable floor opens its challenge. Locked or Won: null. */
fun FloorProgress.openExam(): FloorProgress? = when (this) {
    FloorProgress.Locked, FloorProgress.Won -> null
    is FloorProgress.ChallengeOpen -> this
    FloorProgress.Unlocked, is FloorProgress.Training -> FloorProgress.ChallengeOpen(LESSONS_PER_FLOOR)
}

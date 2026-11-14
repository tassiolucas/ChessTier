package app.chesstier.tabs

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.LESSONS_PER_FLOOR
import app.chesstier.journey.Opponent
import app.chesstier.journey.Roster

enum class TrainingStatus { NotStarted, InProgress, Done }

/** One unlocked character in the Treinos tab: [lessonsDone] of 5 lessons, by floor progress. */
data class TrainingRow(val opponent: Opponent, val lessonsDone: Int, val status: TrainingStatus)

data class TrainingsTabUiState(val rows: List<TrainingRow>) {
    companion object {
        fun from(journey: JourneyProgress): TrainingsTabUiState = TrainingsTabUiState(
            Roster.all.mapNotNull { opponent -> row(opponent, journey.floor(opponent.floor)) },
        )

        private fun row(opponent: Opponent, progress: FloorProgress?): TrainingRow? = when (progress) {
            null, FloorProgress.Locked -> null
            FloorProgress.Unlocked -> TrainingRow(opponent, 0, TrainingStatus.NotStarted)
            is FloorProgress.Training -> TrainingRow(opponent, progress.lessonsDone, TrainingStatus.InProgress)
            is FloorProgress.ChallengeOpen -> TrainingRow(opponent, progress.lessonsDone, TrainingStatus.InProgress)
            FloorProgress.Won -> TrainingRow(opponent, LESSONS_PER_FLOOR, TrainingStatus.Done)
        }
    }
}

/** One of the 12 insignias of the Insígnias tab. */
data class BadgeRow(val opponent: Opponent, val earned: Boolean)

data class BadgesTabUiState(val badges: List<BadgeRow>) {
    val earnedCount: Int get() = badges.count { it.earned }

    companion object {
        fun from(journey: JourneyProgress): BadgesTabUiState = BadgesTabUiState(
            Roster.all.map { BadgeRow(it, earned = journey.floor(it.floor) == FloorProgress.Won) },
        )
    }
}

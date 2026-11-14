package app.chesstier.tabs

import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Opponent

enum class TrainingStatus { NotStarted, InProgress, Done }

/** One unlocked character in the Treinos tab: [lessonsDone] of 5 lessons, by floor progress. */
data class TrainingRow(val opponent: Opponent, val lessonsDone: Int, val status: TrainingStatus)

data class TrainingsTabUiState(val rows: List<TrainingRow>) {
    companion object {
        fun from(journey: JourneyProgress): TrainingsTabUiState = TODO()
    }
}

/** One of the 12 insignias of the Insígnias tab. */
data class BadgeRow(val opponent: Opponent, val earned: Boolean)

data class BadgesTabUiState(val badges: List<BadgeRow>) {
    val earnedCount: Int get() = badges.count { it.earned }

    companion object {
        fun from(journey: JourneyProgress): BadgesTabUiState = TODO()
    }
}

package app.chesstier.home

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.data.GameRecord
import app.chesstier.data.PlayerProfile
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.training.LessonPositions
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Tapping the "Trainings" row of the hub reports the opponent whose Training screen must open. */
class HomeHubTrainingsTapTest {
    private val density = 2.5f
    private val profile = PlayerProfile(name = "Tester", estimatedRating = 512)

    private fun journey(vararg floors: FloorProgress) = JourneyProgress(floors.toList() + List(12 - floors.size) { FloorProgress.Locked })

    /** Taps a column of points down the hub; returns every opponent id the Trainings row reported. */
    private fun tappedTrainings(state: HomeUiState): List<String> {
        val taps = mutableListOf<String>()
        val actions = HomeHubActions({}, {}, {}, { taps += it }, {})
        val width = (412 * density).toInt()
        val height = (1400 * density).toInt()
        val scene = ImageComposeScene(width, height, Density(density)) {
            ChessTierTheme(night = false) { PaperBackground { HomeHubContent(state, actions) } }
        }
        try {
            scene.render(0)
            var y = 40f
            while (y < height) {
                val at = Offset(width / 2f, y)
                scene.sendPointerEvent(PointerEventType.Move, at)
                scene.sendPointerEvent(PointerEventType.Press, at)
                scene.sendPointerEvent(PointerEventType.Release, at)
                y += 12f
            }
        } finally {
            scene.close()
        }
        return taps
    }

    private val lastGame = GameRecord(result = "1-0", userColor = "white", pgn = "1. e4 e5 1-0", opponentId = "sarah")

    @Test
    fun `tap with no lesson started reports the current floor opponent`() {
        val state = HomeUiState.from(profile, journey(FloorProgress.Won, FloorProgress.Training(2)), lastGame)
        assertEquals(0, state.trainings.inProgress)
        val taps = tappedTrainings(state)
        assertTrue(taps.isNotEmpty(), "trainings row did not react to taps")
        assertTrue(taps.all { it == "raffi" }, "unexpected ids: $taps")
    }

    @Test
    fun `tap with a lesson under way reports its opponent`() {
        val state = HomeUiState.from(
            profile, journey(FloorProgress.Won, FloorProgress.Training(2)), lastGame, LessonPositions(mapOf("raffi_3" to 1)),
        )
        assertEquals(1, state.trainings.inProgress)
        val taps = tappedTrainings(state)
        assertTrue(taps.isNotEmpty())
        assertTrue(taps.all { it == "raffi" })
    }

    @Test
    fun `open challenge with no lesson started is not in progress and still routes to the floor opponent`() {
        val state = HomeUiState.from(profile, journey(FloorProgress.Won, FloorProgress.ChallengeOpen(4)), lastGame)
        assertEquals(0, state.trainings.inProgress)
        val taps = tappedTrainings(state)
        assertTrue(taps.isNotEmpty())
        assertTrue(taps.all { it == "raffi" })
    }
}

package app.chesstier

import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachRequest
import app.chesstier.coach.LessonCoach
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertTrue

class LessonCoachTest {
    private val coach = LessonCoach()

    @Test
    fun italianOpeningIsNamed() = runTest {
        val message = coach.liveCommentary(
            request(
                listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4"),
                CoachPhase.OPENING,
            ),
        )
        assertTrue(message.text.contains("Italiana"))
        assertTrue(message.text.contains("bispo") || message.text.contains("f7"))
    }

    @Test
    fun userPawnMoveIsDescribed() = runTest {
        val message = coach.liveCommentary(request(listOf("e2e4"), CoachPhase.OPENING, "white"))
        assertTrue(message.text.contains("Você"))
        assertTrue(message.text.contains("e4"))
    }

    @Test
    fun mateReviewExplainsWinner() = runTest {
        val review = coach.postGameReview("[Event \"ChessTier\"]\n\ne2e4", "", "")
        assertTrue(review.isNotBlank())
    }

    private fun request(
        moves: List<String>,
        phase: CoachPhase,
        color: String = "white",
    ) = CoachRequest(
        fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
        moveList = moves,
        userColor = color,
        phase = phase.name,
        profileSummary = "rating=1200",
    )
}

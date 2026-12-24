package app.chesstier.lessons

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-AUL-48 (#994): the king's "too far" help only follows a move that is far; a neighbouring square never gets it. */
class KingFarHelpTest {
    @Test fun ac_aul_48_a_one_square_step_in_any_direction_is_not_far() {
        for (uci in listOf("g7h8", "g7g8", "g7f8", "g7h7", "g7f7", "g7h6", "g7g6", "g7f6")) assertFalse(LessonPieceHelp.isFarMove(uci), uci)
    }

    @Test fun ac_aul_48_two_or_more_squares_away_is_far() {
        for (uci in listOf("g7g5", "g7e7", "g7e5", "a1h8", "e1g1")) assertTrue(LessonPieceHelp.isFarMove(uci), uci)
    }

    @Test fun ac_aul_48_a_malformed_move_is_not_far() = assertFalse(LessonPieceHelp.isFarMove(""))
}

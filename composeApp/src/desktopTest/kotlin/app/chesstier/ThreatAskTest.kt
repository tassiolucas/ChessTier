package app.chesstier

import app.chesstier.ui.ThreatAsk
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** #62: the "O que ele ameaça?" question must never outlive the live position it was asked on. */
class ThreatAskTest {
    private fun asked(moveCount: Int = 4) = ThreatAsk().also { it.sync(canAsk = true, moveCount = moveCount); it.ask() }

    @Test fun asking_starts_after_ask() {
        assertTrue(asked().asking)
    }

    @Test fun reset_closes_the_question_after_an_answer() {
        val t = asked()
        t.reset()
        assertFalse(t.asking)
    }

    @Test fun leaving_the_live_position_closes_it_and_it_stays_closed_on_return() {
        val t = asked()
        t.sync(canAsk = false, moveCount = 4) // history navigation, game over, review or teaching
        assertFalse(t.asking)
        t.sync(canAsk = true, moveCount = 4)
        assertFalse(t.asking)
    }

    @Test fun any_move_closes_it() {
        val t = asked(moveCount = 4)
        t.sync(canAsk = true, moveCount = 5)
        assertFalse(t.asking)
    }

    @Test fun a_takeback_closes_it() {
        val t = asked(moveCount = 4)
        t.sync(canAsk = true, moveCount = 3)
        assertFalse(t.asking)
    }

    @Test fun same_position_keeps_it_open() {
        val t = asked(moveCount = 4)
        t.sync(canAsk = true, moveCount = 4)
        assertTrue(t.asking)
    }

    @Test fun cannot_ask_outside_the_live_position() {
        val t = ThreatAsk()
        t.sync(canAsk = false, moveCount = 4)
        t.ask()
        assertFalse(t.asking)
    }

    @Test fun reset_closes_it_for_a_new_game_at_the_same_ply() {
        val t = asked(moveCount = 0)
        t.reset()
        assertFalse(t.asking)
    }
}

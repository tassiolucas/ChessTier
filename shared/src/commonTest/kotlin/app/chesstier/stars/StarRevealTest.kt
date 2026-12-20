package app.chesstier.stars

import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-AUL-45 (#963): as estrelas aparecem uma a uma; com Reduzir movimento, o quadro final de uma vez. */
class StarRevealTest {
    @Test fun noneBeforeTheStart() = assertEquals(0, StarReveal.shown(3, 0, reduceMotion = false))

    @Test fun oneByOne() {
        assertEquals(1, StarReveal.shown(3, StarReveal.START_MS, false))
        assertEquals(1, StarReveal.shown(3, StarReveal.START_MS + StarReveal.STEP_MS - 1, false))
        assertEquals(2, StarReveal.shown(3, StarReveal.START_MS + StarReveal.STEP_MS, false))
        assertEquals(3, StarReveal.shown(3, StarReveal.START_MS + 2 * StarReveal.STEP_MS, false))
    }

    @Test fun neverMoreThanEarned() = assertEquals(1, StarReveal.shown(1, 60_000, false))

    @Test fun reduceMotionShowsAllAtOnce() = assertEquals(3, StarReveal.shown(3, 0, reduceMotion = true))

    @Test fun endsWhenTheLastStarLands() {
        assertEquals(StarReveal.START_MS + 2 * StarReveal.STEP_MS, StarReveal.endMs(3))
        assertEquals(0, StarReveal.endMs(0))
    }
}

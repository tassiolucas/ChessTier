package app.chesstier.puzzle

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonReviewTest {
    private fun position(id: String) = LessonPosition(id, "4k3/8/8/8/8/8/8/4K2R w - - 0 1", listOf("h1h8"), 1000, setOf("mate"))
    private fun pack(floor: Int, vararg ids: String) = LessonPack(floor, 800..1200, ids.map(::position))
    private val packs = listOf(pack(1, "a1", "a2", "a3"), pack(2, "b1", "b2"), pack(3, "c1"))

    @Test fun nothingSolvedOffersNothing() {
        assertNull(LessonReview.pick(packs, emptySet(), Random(1)))
    }

    @Test fun solvedIdsOutsideThePacksOfferNothing() {
        assertNull(LessonReview.pick(packs, setOf("bank-puzzle-9"), Random(1)))
    }

    @Test fun onlySolvedPositionsAreDrawnFromEveryFloor() {
        val solved = setOf("a2", "b1", "c1")
        val drawn = (0 until 200).map { assertNotNull(LessonReview.pick(packs, solved, Random(it))).id }.toSet()
        assertEquals(solved, drawn)
        assertTrue(drawn.none { it in setOf("a1", "a3", "b2") })
    }
}

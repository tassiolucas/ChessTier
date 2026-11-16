package app.chesstier.journey

import app.chesstier.analysis.MoveQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdaptiveStrengthTest {
    private val sarah = Roster.forFloor(1)!!

    @Test
    fun startsInTheMiddleOfTheFloorBand() {
        assertEquals(200, AdaptiveStrength.start(sarah))
    }

    @Test
    fun goodMovesRaiseAndBadMovesLowerTheStrength() {
        val mid = AdaptiveStrength.start(sarah)
        assertTrue(AdaptiveStrength.next(mid, sarah, MoveQuality.BEST) > mid)
        assertTrue(AdaptiveStrength.next(mid, sarah, MoveQuality.BLUNDER) < mid)
        assertEquals(mid, AdaptiveStrength.next(mid, sarah, MoveQuality.GOOD))
    }

    @Test
    fun neverLeavesTheBandOfAnyFloor() {
        val qualities = MoveQuality.entries
        Roster.all.forEach { opponent ->
            listOf(MoveQuality.BEST, MoveQuality.BLUNDER).forEach { extreme ->
                var elo = AdaptiveStrength.start(opponent)
                repeat(60) {
                    elo = AdaptiveStrength.next(elo, opponent, extreme)
                    assertTrue(elo in opponent.eloMin..opponent.eloMax, "${opponent.id}: $elo")
                }
            }
            qualities.forEach {
                assertTrue(AdaptiveStrength.next(opponent.eloMax + 500, opponent, it) in opponent.eloMin..opponent.eloMax)
            }
        }
    }

    @Test
    fun floorsTwoToFourKeepTheirBands() {
        assertEquals(400 to 800, Roster.forFloor(2)!!.let { it.eloMin to it.eloMax })
        assertEquals(800 to 1000, Roster.forFloor(3)!!.let { it.eloMin to it.eloMax })
        assertEquals(1000 to 1200, Roster.forFloor(4)!!.let { it.eloMin to it.eloMax })
    }

    @Test
    fun reachesBothEdgesOfTheBand() {
        var up = AdaptiveStrength.start(sarah)
        var down = up
        repeat(60) {
            up = AdaptiveStrength.next(up, sarah, MoveQuality.BEST)
            down = AdaptiveStrength.next(down, sarah, MoveQuality.BLUNDER)
        }
        assertEquals(sarah.eloMax, up)
        assertEquals(sarah.eloMin, down)
    }
}

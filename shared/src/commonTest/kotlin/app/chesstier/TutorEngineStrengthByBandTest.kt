package app.chesstier

import app.chesstier.engine.EngineKind
import app.chesstier.engine.STOCKFISH_ELO_MAX
import app.chesstier.engine.STOCKFISH_ELO_MIN
import app.chesstier.engine.opponentFor
import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The exam engine of each tutor matches the tutor's Elo band, and gets stronger floor by floor (#290-#300). */
class TutorEngineStrengthByBandTest {
    private fun spec(floor: Int) = opponentFor(Roster.forFloor(floor)!!.challengeEngineElo)

    @Test fun examEloIsTheCeilingOfTheBand() {
        for (t in Roster.all) assertEquals(t.eloMax, t.challengeEngineElo, t.id)
    }

    @Test fun engineKindFollowsTheBand() {
        for (t in Roster.all) {
            val kind = spec(t.floor).kind
            val expected = when {
                t.eloMax < 1100 -> EngineKind.STOCKFISH
                t.eloMax <= 1900 -> EngineKind.HUMAN_MAIA
                else -> EngineKind.STOCKFISH
            }
            assertEquals(expected, kind, t.id)
        }
    }

    @Test fun maiaFloorsPlayWithinHalfABinOfTheCeiling() {
        for (t in Roster.all.filter { spec(it.floor).kind == EngineKind.HUMAN_MAIA }) {
            val s = spec(t.floor)
            assertTrue(s.maiaBin in (t.eloMax - 100)..(t.eloMax + 100), "${t.id}: bin ${s.maiaBin} outside band ${t.eloMin}-${t.eloMax}")
            assertEquals(0.0, s.randomMoveRate, t.id)
        }
    }

    @Test fun stockfishFloorsAboveTheCalibratedRangePlayAtTheCeilingWithoutBlunders() {
        for (t in Roster.all.filter { it.eloMax > 1900 }) {
            val s = spec(t.floor)
            assertEquals(t.eloMax.coerceIn(STOCKFISH_ELO_MIN, STOCKFISH_ELO_MAX), s.elo, t.id)
            assertEquals(20, s.skillLevel, t.id)
            assertEquals(0.0, s.randomMoveRate, t.id)
        }
    }

    @Test fun beginnerFloorsUseSkillZeroWithRandomMovesThatShrinkFloorByFloor() {
        val beginners = Roster.all.filter { it.eloMax < 1100 }
        assertTrue(beginners.size >= 3)
        for (t in beginners) {
            assertEquals(0, spec(t.floor).skillLevel, t.id)
            assertTrue(spec(t.floor).randomMoveRate > 0.0, t.id)
        }
        val rates = beginners.map { spec(it.floor).randomMoveRate }
        assertTrue(rates.zipWithNext().all { (a, b) -> a > b }, "rates=$rates")
    }

    @Test fun strengthNeverDropsFromOneFloorToTheNext() {
        // Effective Elo: blunder rate only exists below 1100, where the nominal Elo is already the band ceiling.
        val elos = Roster.all.map { spec(it.floor).let { s -> if (s.kind == EngineKind.HUMAN_MAIA) s.maiaBin else s.elo } }
        val upper = elos.drop(3)
        assertTrue(upper.zipWithNext().all { (a, b) -> a <= b }, "elos=$elos")
    }
}

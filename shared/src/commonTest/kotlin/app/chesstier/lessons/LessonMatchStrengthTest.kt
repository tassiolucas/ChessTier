package app.chesstier.lessons

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Força do bot nas partidas das lições 9 a 15 de cada tutor (AC-AUL-11: o oponente tem Elo menor que o do tutor).
 * Decisão do Tássio na Mesa de 30/11 (cartão d-andar1-516): não há mais moradores; o mapa de dentro são as lições com
 * o tutor. Só a escada de Elo sobrevive, e sem nome, papel, falas ou retrato de morador.
 */
class LessonMatchStrengthTest {
    private fun stop(trail: TutorLessons, number: Int) = trail.lessons.first { it.number == number }

    @Test fun strengthStaysInsideTheFloorBandAndRisesAcrossTheSevenGames() {
        for (f in 1..Roster.FLOORS) {
            val band = checkNotNull(Roster.forFloor(f))
            val elos = (9..15).map { checkNotNull(LessonMatchStrength.eloAt(f, it)) }
            assertTrue(elos.all { it > band.eloMin && it < band.eloMax }, "floor $f: $elos")
            assertEquals(elos.sorted().distinct(), elos, "floor $f")
        }
    }

    @Test fun strengthFollowsTheBriefOffsetsOfTheBand() {
        val narrow = listOf(20, 50, 80, 110, 140, 170, 190)
        val wide = listOf(40, 100, 160, 220, 280, 340, 380)
        for (f in 1..Roster.FLOORS) {
            val band = checkNotNull(Roster.forFloor(f))
            val expected = if (band.eloMax - band.eloMin == 400) wide else narrow
            assertEquals(expected, (9..15).map { checkNotNull(LessonMatchStrength.eloAt(f, it)) - band.eloMin }, "floor $f")
        }
    }

    @Test fun sarahsLessonsKeepTheirStrength() {
        assertEquals(40, LessonMatchStrength.forStop(TutorLessons.SARAH, stop(TutorLessons.SARAH, 9)))
        assertEquals(100, LessonMatchStrength.forStop(TutorLessons.SARAH, stop(TutorLessons.SARAH, 10)))
        assertEquals(500, LessonMatchStrength.forStop(TutorLessons.RAFFI, stop(TutorLessons.RAFFI, 10)))
    }

    @Test fun puzzleStopsHaveNoStrengthAndGameStopsDo() {
        for (trail in TutorLessons.all.filter { it.lessons.isNotEmpty() }) for (s in trail.lessons) {
            val elo = LessonMatchStrength.forStop(trail, s)
            if (s.kind is LessonFormat.Puzzles) assertNull(elo, "${trail.tutorId} ${s.number}")
            else assertNotNull(elo, "${trail.tutorId} ${s.number}")
        }
    }
}

package app.chesstier.lessons

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ResidentRosterTest {
    private val trails = listOf(TutorLessons.SARAH, TutorLessons.RAFFI)

    @Test fun everyGameStopHasAResidentAndPuzzleStopsHaveNone() {
        for (trail in trails) for (stop in trail.lessons) {
            val resident = ResidentRoster.forStop(trail, stop)
            if (stop.kind is LessonFormat.Puzzles) assertNull(resident, "${trail.tutorId} ${stop.number}")
            else assertNotNull(resident, "${trail.tutorId} ${stop.number}")
        }
    }

    @Test fun residentStrengthStaysInsideTheFloorBandAndGrowsWithTheStop() {
        for (trail in trails) {
            val band = checkNotNull(Roster.byId(trail.tutorId))
            val elos = trail.lessons.mapNotNull { ResidentRoster.forStop(trail, it) }.map { it.elo }
            assertTrue(elos.all { it >= band.eloMin && it < band.eloMax }, "${trail.tutorId}: $elos")
            assertEquals(elos.sorted(), elos)
            assertEquals(elos.distinct(), elos)
        }
    }

    @Test fun sarahsResidentsKeepTheStrengthTheStopsAlreadyHad() {
        val stop9 = TutorLessons.SARAH.lessons.first { it.number == 9 }
        assertEquals(225, ResidentRoster.forStop(TutorLessons.SARAH, stop9)?.elo)
    }

    @Test fun residentCarriesPlaceAndPortraitPathInTheTutorPack() {
        val stop = TutorLessons.RAFFI.lessons.first { it.number == 10 }
        val resident = assertNotNull(ResidentRoster.forStop(TutorLessons.RAFFI, stop))
        assertEquals("Praia dos Mil Passos", resident.place)
        assertEquals("v1/raffi/npcs/${resident.id}.png", resident.portraitPath)
        assertEquals("resident_${resident.id}_name", resident.nameKey)
    }

    @Test fun residentIdsAreUniqueAcrossTrails() {
        val ids = trails.flatMap { t -> t.lessons.mapNotNull { ResidentRoster.forStop(t, it)?.id } }
        assertEquals(ids.distinct(), ids)
    }
}

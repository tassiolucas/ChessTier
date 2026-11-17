package app.chesstier.lessons

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ResidentRosterTest {
    private val slotStops = mapOf('a' to listOf(9, 10), 'b' to listOf(11, 12), 'c' to listOf(13, 14), 'd' to listOf(15))
    private fun floor(n: Int) = ResidentRoster.all.filter { it.floor == n }

    @Test fun thereAre48ResidentsFourPerFloorWithUniqueIds() {
        assertEquals(48, ResidentRoster.all.size)
        for (f in 1..Roster.FLOORS) assertEquals(listOf('a', 'b', 'c', 'd'), floor(f).map { it.slot }, "floor $f")
        assertEquals(48, ResidentRoster.all.map { it.id }.distinct().size)
    }

    @Test fun slotsPlayTheFixedLessonsOnEveryFloor() {
        for (r in ResidentRoster.all) assertEquals(slotStops.getValue(r.slot), r.stops, r.id)
    }

    @Test fun everyGameStopOfEveryFloorHasExactlyOneResident() {
        for (f in 1..Roster.FLOORS) for (stop in 9..15) assertEquals(1, floor(f).count { stop in it.stops }, "floor $f stop $stop")
    }

    @Test fun residentBelongsToItsTutorAndPlace() {
        for (r in ResidentRoster.all) {
            assertEquals(Roster.forFloor(r.floor)?.id, r.tutorId)
            assertTrue(r.place.isNotBlank(), r.id)
        }
        assertEquals("Rua dos Gatos", floor(1).first().place)
    }

    @Test fun strengthStaysInsideTheFloorBandAndRisesAcrossTheSevenGames() {
        for (f in 1..Roster.FLOORS) {
            val band = checkNotNull(Roster.forFloor(f))
            val elos = (9..15).map { stop -> floor(f).first { stop in it.stops }.eloAt(stop) }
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
            val offsets = (9..15).map { stop -> floor(f).first { stop in it.stops }.eloAt(stop) - band.eloMin }
            assertEquals(expected, offsets, "floor $f")
        }
    }

    @Test fun sarahsFirstResidentIsDonaCidaAtElo40ThenAt100() {
        val cida = floor(1).first()
        assertEquals(40, cida.eloAt(9))
        assertEquals(100, cida.eloAt(10))
        assertEquals("npc_f1_a_name", cida.nameKey)
        assertEquals("npc_f1_a_role", cida.roleKey)
        assertEquals("npc_f1_a_challenge", cida.challengeKey)
    }

    @Test fun puzzleStopsHaveNoResidentAndGameStopsDo() {
        for (trail in TutorLessons.all.filter { it.lessons.isNotEmpty() }) for (stop in trail.lessons) {
            val resident = ResidentRoster.forStop(trail, stop)
            if (stop.kind is LessonFormat.Puzzles) assertNull(resident, "${trail.tutorId} ${stop.number}")
            else assertNotNull(resident, "${trail.tutorId} ${stop.number}")
        }
    }

    @Test fun encounterCarriesTheStopStrengthAndPortraitPath() {
        val stop = TutorLessons.RAFFI.lessons.first { it.number == 10 }
        val resident = assertNotNull(ResidentRoster.forStop(TutorLessons.RAFFI, stop))
        assertEquals("Praia dos Mil Passos", resident.place)
        assertEquals(500, resident.elo)
        assertEquals("v1/raffi/npcs/a.png", resident.portraitPath)
    }

    @Test fun closingLineIsTheWinLineOnlyWhenThePlayerWon() {
        val r = Resident(floor(1).first(), 9)
        assertEquals("npc_f1_a_win", r.closingKey(1.0))
        assertEquals("npc_f1_a_lose", r.closingKey(0.0))
        assertEquals("npc_f1_a_lose", r.closingKey(0.5))
        assertEquals("npc_f1_a_lose", r.closingKey(null))
    }
}

package app.chesstier.academy

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster

/** One floor of the lessons tower: the tutor's Elo band, [minElo] inclusive to [maxElo] exclusive. */
data class TutorBand(val floor: Int, val minElo: Int, val maxElo: Int)

/** Elo range shown for content: [min] inclusive to [max] exclusive, e.g. a ficha taught at N2..N3 is 1000-2000. */
data class EloSpan(val min: Int, val max: Int)

/** The 12 tutor bands (curriculum, board 5a). Academy content is tagged by these, not by N1-N4 (#412). */
object TutorBands {
    /** Single source of the bands: the roster's tutors (floor, eloMin, eloMax). */
    val all: List<TutorBand> = Roster.all.map { TutorBand(it.floor, it.eloMin, it.eloMax) }

    /** Band of the player's Elo; ratings outside 0..3000 clamp to the first or last floor. */
    fun forElo(elo: Int): TutorBand = all.lastOrNull { elo >= it.minElo } ?: all.first()

    /** Legacy content levels N1..N4 as Elo ranges, [lo, hi): 0-1000, 1000-1600, 1600-2000, 2000+. */
    private val levelElo = listOf(0 to 1000, 1000 to 1600, 1600 to 2000, 2000 to 3000)

    /** Floors covered by a legacy content level 1..4 (N1..N4). */
    fun floorsOfLevel(level: Int): IntRange = floorsOfLevels(level..level)

    /** Floors covered by a legacy level range, e.g. a ficha with N2..N3. */
    fun floorsOfLevels(levels: IntRange): IntRange {
        require(levels.first in 1..4 && levels.last in 1..4 && !levels.isEmpty()) { "levels must be within 1..4: $levels" }
        val lo = levelElo[levels.first - 1].first
        val hi = levelElo[levels.last - 1].second
        return forElo(lo).floor..forElo(hi - 1).floor
    }

    /** Elo range covered by legacy content levels 1..4 (N1..N4). */
    fun eloSpan(levels: IntRange): EloSpan {
        val floors = floorsOfLevels(levels)
        return EloSpan(all[floors.first - 1].minElo, all[floors.last - 1].maxElo)
    }

    /** Floors whose tutor the player can already meet (not Locked): the name shows on the chip, otherwise "???". */
    fun unlockedFloors(journey: JourneyProgress): Set<Int> = all.map { it.floor }.filter { journey.floor(it) != FloorProgress.Locked }.toSet()

    /** Floors whose tutor was beaten: the insignia shows on the chip. */
    fun wonFloors(journey: JourneyProgress): Set<Int> = all.map { it.floor }.filter { journey.floor(it) == FloorProgress.Won }.toSet()
}

package app.chesstier.journey

/** Resource keys (never Compose types, never display text) the UI resolves into images and strings. */
data class OpponentResources(
    val portrait: String,
    val poses: String,
    val pieceSet: String,
    val boardColors: String,
    val intro: String,
    val theme: String,
    val neighborhood: String,
    val subject: String,
    val insigniaName: String,
) {
    companion object {
        fun forSlug(slug: String) = OpponentResources(
            portrait = "opponent_${slug}_portrait",
            poses = "opponent_${slug}_poses",
            pieceSet = "opponent_${slug}_pieces",
            boardColors = "opponent_${slug}_board",
            intro = "opponent_${slug}_intro",
            theme = "opponent_${slug}_theme",
            neighborhood = "opponent_${slug}_neighborhood",
            subject = "opponent_${slug}_subject",
            insigniaName = "insignia_${slug}_name",
        )
    }
}

/** Floor emblem earned by beating the floor challenge. Not a concept seal (see badge/Badges.kt). */
data class FloorInsignia(val id: String, val nameKey: String)

/** One of the 12 opponents; each owns one floor of the journey. */
data class Opponent(
    val id: String,
    val floor: Int,
    val name: String,
    val eloMin: Int,
    val eloMax: Int,
    val insignia: FloorInsignia,
    /** Grammatical gender for texts ("a Sarah", "o Raffi"). */
    val feminine: Boolean,
    val resources: OpponentResources = OpponentResources.forSlug(id),
) {
    init {
        require(floor in 1..Roster.FLOORS) { "floor out of range: $floor" }
        require(id.isNotBlank() && name.isNotBlank()) { "id and name must not be blank" }
        require(eloMin in 0 until eloMax) { "invalid Elo band: $eloMin-$eloMax" }
    }

    /** Challenge engine strength, derived from the floor band: the floor's ceiling is the boss level. */
    val challengeEngineElo: Int get() = eloMax
}

object Roster {
    const val FLOORS = 12

    private fun o(floor: Int, id: String, name: String, min: Int, max: Int, feminine: Boolean) = Opponent(
        id, floor, name, min, max,
        FloorInsignia("insignia_$id", OpponentResources.forSlug(id).insigniaName),
        feminine,
    )

    val all: List<Opponent> = listOf(
        o(1, "sarah", "Sarah", 0, 400, true),
        o(2, "raffi", "Raffi", 400, 800, false),
        o(3, "carol", "Carol", 800, 1000, true),
        o(4, "roberto", "Roberto", 1000, 1200, false),
        o(5, "lygia", "Lygia", 1200, 1400, true),
        o(6, "vitor", "Vitor", 1400, 1600, false),
        o(7, "kamila", "Kamila", 1600, 1800, true),
        o(8, "laura", "Laura", 1800, 2000, true),
        o(9, "thiele", "Thiele", 2000, 2200, true),
        o(10, "igor", "Igor", 2200, 2400, false),
        o(11, "raphael", "Raphael", 2400, 2800, false),
        o(12, "fabiano", "Fabiano", 2800, 3000, false),
    )

    fun forFloor(floor: Int): Opponent? = all.getOrNull(floor - 1)
    fun byId(id: String): Opponent? = all.firstOrNull { it.id == id }
}

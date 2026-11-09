package app.chesstier.journey

/** Resource ids (never Compose types) the UI resolves into portrait, poses, piece set, board colors and intro. */
data class OpponentResources(
    val portrait: String,
    val poses: String,
    val pieceSet: String,
    val boardColors: String,
    val intro: String,
) {
    companion object {
        fun forSlug(slug: String) = OpponentResources(
            portrait = "opponent_${slug}_portrait",
            poses = "opponent_${slug}_poses",
            pieceSet = "opponent_${slug}_pieces",
            boardColors = "opponent_${slug}_board",
            intro = "opponent_${slug}_intro",
        )
    }
}

/** Floor emblem earned by beating the floor challenge. Not a concept seal (see badge/Badges.kt). */
data class FloorInsignia(val id: String, val name: String)

/** One of the 12 opponents; each owns one floor of the journey. */
data class Opponent(
    val id: String,
    val floor: Int,
    val name: String,
    val eloMin: Int,
    val eloMax: Int,
    val theme: String,
    val neighborhood: String,
    val subject: String,
    val insignia: FloorInsignia,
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

    private fun o(
        floor: Int, id: String, name: String, min: Int, max: Int,
        theme: String, hood: String, subject: String, insignia: String,
    ) = Opponent(id, floor, name, min, max, theme, hood, subject, FloorInsignia("insignia_$id", insignia))

    val all: List<Opponent> = listOf(
        o(1, "sarah", "Sarah", 0, 400, "Gatos", "Rua dos Gatos", "movimentos e regras", "Pata"),
        o(2, "raffi", "Raffi", 400, 800, "Caranguejos arqueiros", "Píer", "capturas e valor das peças", "Concha"),
        o(3, "carol", "Carol", 800, 1000, "Química", "Laboratório", "princípios de abertura", "Proveta"),
        o(4, "roberto", "Roberto", 1000, 1200, "Jogos de luta", "Fliperama", "táticas: garfo, cravada, espeto", "Combo"),
        o(5, "lygia", "Lygia", 1200, 1400, "Futebol e esportes", "Estádio", "coordenação das peças", "Apito"),
        o(6, "vitor", "Vitor", 1400, 1600, "Drones", "Hangar", "planos do meio-jogo", "Hélice"),
        o(7, "kamila", "Kamila", 1600, 1800, "Biologia", "Estufa", "estrutura de peões", "DNA"),
        o(8, "laura", "Laura", 1800, 2000, "Socialismo e dança", "Salão", "iniciativa e tempo", "Estrela"),
        o(9, "thiele", "Thiele", 2000, 2200, "Cachorros", "Parque", "finais de rei e peões", "Coleira"),
        o(10, "igor", "Igor", 2200, 2400, "Aventura", "Floresta", "repertório de aberturas", "Espada"),
        o(11, "raphael", "Raphael", 2400, 2800, "Robôs e IAs", "Fábrica", "cálculo e análise", "Engrenagem"),
        o(12, "fabiano", "Fabiano", 2800, 3000, "Armas e guerra", "Quartel", "ataque ao rei e sacrifícios", "Medalha"),
    )

    fun forFloor(floor: Int): Opponent? = all.getOrNull(floor - 1)
    fun byId(id: String): Opponent? = all.firstOrNull { it.id == id }
}

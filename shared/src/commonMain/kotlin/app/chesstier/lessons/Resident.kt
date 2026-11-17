package app.chesstier.lessons

import app.chesstier.journey.Roster

/**
 * One of the 48 neighbourhood residents (#368): four per floor. Slot a plays stops 9-10, b 11-12, c 13-14 and d the
 * last stop (the place's guardian, the strongest before the tutor). Display text lives in string resources under [keyPrefix].
 */
class ResidentProfile(val floor: Int, val slot: Char, val tutorId: String, val place: String, val stops: List<Int>, val elos: List<Int>) {
    init {
        require(stops.size == elos.size && stops.isNotEmpty()) { "resident $tutorId/$slot: stops and elos differ" }
    }

    val id: String get() = "${tutorId}_$slot"
    private val keyPrefix: String get() = "npc_f${floor}_$slot"
    val nameKey: String get() = "${keyPrefix}_name"
    val roleKey: String get() = "${keyPrefix}_role"
    val challengeKey: String get() = "${keyPrefix}_challenge"
    val winKey: String get() = "${keyPrefix}_win"
    val loseKey: String get() = "${keyPrefix}_lose"

    /** Bot strength at [stop]; the same resident grows between their stops. */
    fun eloAt(stop: Int): Int = elos[stops.indexOf(stop).also { require(it >= 0) { "$id does not play stop $stop" } }]
}

/** A resident met at one game stop: [elo] is the bot strength of that stop. */
data class Resident(val profile: ResidentProfile, val stop: Int) {
    val id: String get() = profile.id
    val place: String get() = profile.place
    val elo: Int get() = profile.eloAt(stop)
    val nameKey: String get() = profile.nameKey

    /** Portrait inside the tutor's asset pack; a generic local placeholder is shown until it exists. */
    val portraitPath: String get() = "v1/${profile.tutorId}/npcs/${profile.slot}.png"

    /** Closing line key: the win line when the player won, otherwise the lose line (defeat, draw or abandon). */
    fun closingKey(playerScore: Double?): String = if (playerScore == 1.0) profile.winKey else profile.loseKey
}

/** Who stands behind each game stop of a floor. Puzzle stops have no resident. */
object ResidentRoster {
    private class Spec(val floor: Int, val slot: Char, val stops: List<Int>, val elos: List<Int>)

    private val PLACES = mapOf(
        1 to "Rua dos Gatos", 2 to "Praia dos Mil Passos", 3 to "Laboratório das Cores", 4 to "Ginásio do Último Round",
        5 to "Estádio da Colina", 6 to "Mirante das Nuvens", 7 to "Jardim Escondido", 8 to "Salão da Praça Vermelha",
        9 to "Parque do Latido", 10 to "Floresta das Lendas", 11 to "Oficina Eletrizante", 12 to "Fortaleza do Estrategista",
    )

    val all: List<ResidentProfile> = listOf(
        Spec(1, 'a', listOf(9, 10), listOf(40, 100)),
        Spec(1, 'b', listOf(11, 12), listOf(160, 220)),
        Spec(1, 'c', listOf(13, 14), listOf(280, 340)),
        Spec(1, 'd', listOf(15), listOf(380)),
        Spec(2, 'a', listOf(9, 10), listOf(440, 500)),
        Spec(2, 'b', listOf(11, 12), listOf(560, 620)),
        Spec(2, 'c', listOf(13, 14), listOf(680, 740)),
        Spec(2, 'd', listOf(15), listOf(780)),
        Spec(3, 'a', listOf(9, 10), listOf(820, 850)),
        Spec(3, 'b', listOf(11, 12), listOf(880, 910)),
        Spec(3, 'c', listOf(13, 14), listOf(940, 970)),
        Spec(3, 'd', listOf(15), listOf(990)),
        Spec(4, 'a', listOf(9, 10), listOf(1020, 1050)),
        Spec(4, 'b', listOf(11, 12), listOf(1080, 1110)),
        Spec(4, 'c', listOf(13, 14), listOf(1140, 1170)),
        Spec(4, 'd', listOf(15), listOf(1190)),
        Spec(5, 'a', listOf(9, 10), listOf(1220, 1250)),
        Spec(5, 'b', listOf(11, 12), listOf(1280, 1310)),
        Spec(5, 'c', listOf(13, 14), listOf(1340, 1370)),
        Spec(5, 'd', listOf(15), listOf(1390)),
        Spec(6, 'a', listOf(9, 10), listOf(1420, 1450)),
        Spec(6, 'b', listOf(11, 12), listOf(1480, 1510)),
        Spec(6, 'c', listOf(13, 14), listOf(1540, 1570)),
        Spec(6, 'd', listOf(15), listOf(1590)),
        Spec(7, 'a', listOf(9, 10), listOf(1620, 1650)),
        Spec(7, 'b', listOf(11, 12), listOf(1680, 1710)),
        Spec(7, 'c', listOf(13, 14), listOf(1740, 1770)),
        Spec(7, 'd', listOf(15), listOf(1790)),
        Spec(8, 'a', listOf(9, 10), listOf(1820, 1850)),
        Spec(8, 'b', listOf(11, 12), listOf(1880, 1910)),
        Spec(8, 'c', listOf(13, 14), listOf(1940, 1970)),
        Spec(8, 'd', listOf(15), listOf(1990)),
        Spec(9, 'a', listOf(9, 10), listOf(2020, 2050)),
        Spec(9, 'b', listOf(11, 12), listOf(2080, 2110)),
        Spec(9, 'c', listOf(13, 14), listOf(2140, 2170)),
        Spec(9, 'd', listOf(15), listOf(2190)),
        Spec(10, 'a', listOf(9, 10), listOf(2220, 2250)),
        Spec(10, 'b', listOf(11, 12), listOf(2280, 2310)),
        Spec(10, 'c', listOf(13, 14), listOf(2340, 2370)),
        Spec(10, 'd', listOf(15), listOf(2390)),
        Spec(11, 'a', listOf(9, 10), listOf(2440, 2500)),
        Spec(11, 'b', listOf(11, 12), listOf(2560, 2620)),
        Spec(11, 'c', listOf(13, 14), listOf(2680, 2740)),
        Spec(11, 'd', listOf(15), listOf(2780)),
        Spec(12, 'a', listOf(9, 10), listOf(2820, 2850)),
        Spec(12, 'b', listOf(11, 12), listOf(2880, 2910)),
        Spec(12, 'c', listOf(13, 14), listOf(2940, 2970)),
        Spec(12, 'd', listOf(15), listOf(2990)),
    ).map { s ->
        val tutor = checkNotNull(Roster.forFloor(s.floor)) { "no tutor for floor ${s.floor}" }
        ResidentProfile(s.floor, s.slot, tutor.id, PLACES.getValue(s.floor), s.stops, s.elos)
    }

    fun forStop(trail: TutorLessons, stop: Lesson): Resident? {
        if (stop.kind is LessonFormat.Puzzles) return null
        return all.firstOrNull { it.tutorId == trail.tutorId && stop.number in it.stops }?.let { Resident(it, stop.number) }
    }
}

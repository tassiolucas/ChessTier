package app.chesstier.academy.tactics

enum class TacticsGroup { MOTIVES, MATES, PHASE }

/** A Lichess puzzle theme [key] with the lowest and highest recommended level (1..4, N1..N4). */
class TacticsTheme(val key: String, val group: TacticsGroup, val levels: IntRange)

/** The Lichess themes the Academy offers, by group (names and short definitions live in strings.xml). */
object TacticsCatalog {
    private fun m(key: String, levels: IntRange) = TacticsTheme(key, TacticsGroup.MOTIVES, levels)
    private fun mate(key: String, levels: IntRange) = TacticsTheme(key, TacticsGroup.MATES, levels)
    private fun phase(key: String, levels: IntRange) = TacticsTheme(key, TacticsGroup.PHASE, levels)

    val themes: List<TacticsTheme> = listOf(
        m("hangingPiece", 1..1), m("fork", 1..1), m("pin", 1..1), m("skewer", 1..2),
        m("discoveredAttack", 2..2), m("doubleCheck", 2..2), m("trappedPiece", 2..2), m("deflection", 2..2),
        m("sacrifice", 2..2), m("attraction", 2..3), m("interference", 3..3), m("zugzwang", 3..3),
        m("capturingDefender", 2..2), m("intermezzo", 3..3), m("xRayAttack", 3..3), m("quietMove", 3..3),
        m("exposedKing", 2..2), m("attackingF2F7", 1..1), m("advancedPawn", 2..2), m("promotion", 1..1),
        mate("backRankMate", 1..1), mate("smotheredMate", 2..2), mate("anastasiaMate", 2..2), mate("arabianMate", 2..2),
        mate("bodenMate", 2..2), mate("balestraMate", 3..3), mate("hookMate", 2..2), mate("doubleBishopMate", 2..2),
        phase("opening", 1..2), phase("middlegame", 2..3), phase("endgame", 1..3), phase("pawnEndgame", 1..2),
        phase("rookEndgame", 2..3), phase("bishopEndgame", 2..3), phase("knightEndgame", 2..3), phase("queenEndgame", 3..3),
    )
    private val index = themes.associateBy { it.key }

    fun inGroup(group: TacticsGroup): List<TacticsTheme> = themes.filter { it.group == group }
    fun byKey(key: String): TacticsTheme? = index[key]
}

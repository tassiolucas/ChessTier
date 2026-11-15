package app.chesstier.academy.openings

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Who the opening is mainly studied for. */
@Serializable
enum class FichaSide {
    @SerialName("white") WHITE,
    @SerialName("black") BLACK,
}

/** A named side line of a ficha: [pgn] is standard English SAN; [idea] is shown to the user (pt-BR). */
@Serializable
data class FichaLine(val name: String, val pgn: String, val idea: String)

/**
 * One opening study card. Moves are English SAN (`Nf3`) so the engine can replay them; text for the user is pt-BR and
 * shows pieces with the Portuguese letters via [PortugueseNotation].
 */
@Serializable
data class Ficha(
    val id: String,
    val eco: String,
    val name: String,
    val side: FichaSide,
    val levelMin: Int,
    val levelMax: Int,
    val pgn: String,
    val why: String,
    val whitePlans: List<String>,
    val blackPlans: List<String>,
    val structure: String,
    val variations: List<FichaLine> = emptyList(),
    val traps: List<FichaLine> = emptyList(),
    /** Why the opening has no famous trap (required when [traps] is empty). */
    val noTrapsNote: String? = null,
)

/** One ECO letter (A..E) with a pt-BR name and a one-line summary. */
@Serializable
data class FichaFamily(val eco: String, val name: String, val summary: String)

@Serializable
data class FichaBook(val fichas: List<Ficha>, val families: List<FichaFamily> = emptyList())

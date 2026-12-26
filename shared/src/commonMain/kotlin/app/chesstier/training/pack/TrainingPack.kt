package app.chesstier.training.pack

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Phase of the game a pack teaches; the same engine trains all three. */
@Serializable
enum class PackPhase {
    @SerialName("opening") OPENING,
    @SerialName("middlegame") MIDDLEGAME,
    @SerialName("endgame") ENDGAME,
}

/** The side the student plays. */
@Serializable
enum class PackSide {
    @SerialName("white") WHITE,
    @SerialName("black") BLACK,
}

/**
 * One move of a line, English SAN (`Nf3`). Only the student's moves must be explained:
 * [why] is the idea in one sentence, [plan] the plan it serves, [tags] concept labels (desenvolvimento, centro, cravada…),
 * [reply] what the opponent typically answers. Text is pt-BR; pieces use the Portuguese letters (C, B, T, D, R).
 */
@Serializable
data class PackMove(
    val san: String,
    val why: String? = null,
    val plan: String? = null,
    val tags: List<String> = emptyList(),
    val reply: String? = null,
)

/** A line (opening) or a theme/technique sequence (middlegame, endgames) from [startFen] (null = standard start). */
@Serializable
data class PackLine(
    val id: String, val name: String, val moves: List<PackMove>, val startFen: String? = null,
    /** Why this line is worth learning, when it has a text of its own; null shows no "why" (the pack's [TrainingPack.intro] is the first line's). */
    val intro: PackIntro? = null,
)

/** Why the opening or theme is worth learning, before any move is played. */
@Serializable
data class PackIntro(val why: String, val plan: String? = null)

/** Training pack, schema v1. Lives in R2 at `v1/training/<track>/<id>.json`; cards are derived, never stored. */
@Serializable
data class TrainingPack(
    val schema: Int,
    val id: String,
    val title: String,
    val phase: PackPhase,
    val eloMin: Int,
    val eloMax: Int,
    val side: PackSide,
    val intro: PackIntro,
    val lines: List<PackLine>,
    /** ECO code, required for openings. */
    val eco: String? = null,
) {
    /** [lineId] when it names a variant or trap this pack still has; null for the main line, an unknown id (an older save) or no id: those train the main line. */
    fun trainableLine(lineId: String?): String? = lineId?.takeIf { id -> lines.drop(1).any { it.id == id } }

    companion object { const val SCHEMA = 1 }
}

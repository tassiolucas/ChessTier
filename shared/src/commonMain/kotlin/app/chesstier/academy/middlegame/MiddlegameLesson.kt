package app.chesstier.academy.middlegame

import app.chesstier.academy.EloSpan
import app.chesstier.academy.TutorBands

/** The four sections of the Middlegame area of the Academy (prancha 6g). */
enum class MiddlegameSection(val levelFrom: Int, val levelTo: Int) {
    Fundamentals(1, 2),
    Imbalances(2, 3),
    PawnStructures(2, 4),
    PlanningCalculation(3, 3),
}

/** The 14 typical pawn structures taught in the section "Estruturas de peões" (spec academia-literatura 3.5). */
enum class PawnStructureTopic(val levelFrom: Int, val levelTo: Int) {
    IsolatedQueenPawn(3, 3),
    HangingPawns(3, 3),
    Carlsbad(3, 3),
    SlavCaroKann(3, 3),
    FrenchChain(2, 3),
    MaroczyBind(3, 3),
    Hedgehog(4, 4),
    Scheveningen(3, 3),
    SicilianD5Hole(3, 3),
    KingsIndianClosed(3, 3),
    Benoni(4, 4),
    Stonewall(3, 3),
    CentreTypes(2, 2),
    Majorities(2, 3),
}

/**
 * The real game a lesson position comes from, so anyone can check it: players, event, year, and the [uci] moves from the initial
 * position up to the lesson position (after [ply] half-moves). Source of the PGN: pgnmentor.com (public-domain game scores).
 */
class GameSource(
    val white: String,
    val black: String,
    val event: String,
    val year: Int,
    val ply: Int,
    val uci: String,
)

/**
 * One short lesson: a legal [fen], the question "qual o plano?" with exactly three options and the index of the right one.
 * User-facing text (title, intro, options, explanation) lives in the pt-BR strings, keyed by [id].
 */
class MiddlegameLesson(
    val id: String,
    val section: MiddlegameSection,
    val fen: String,
    val correctOption: Int,
    val topic: PawnStructureTopic? = null,
    /** For outpost lessons: the square (e.g. "d5") the side to move wants to occupy; it must be out of reach of enemy pawns. */
    val outpost: String? = null,
    /** The real game the position was taken from; required for the pawn-structure lessons. */
    val source: GameSource? = null,
) {
    /** Elo range of the lesson: its pawn-structure topic when it has one, else its section. */
    val eloSpan: EloSpan
        get() = TutorBands.eloSpan(topic?.let { it.levelFrom..it.levelTo } ?: (section.levelFrom..section.levelTo))
}

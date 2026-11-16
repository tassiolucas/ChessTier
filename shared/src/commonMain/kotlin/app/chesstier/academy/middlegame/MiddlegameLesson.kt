package app.chesstier.academy.middlegame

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
)

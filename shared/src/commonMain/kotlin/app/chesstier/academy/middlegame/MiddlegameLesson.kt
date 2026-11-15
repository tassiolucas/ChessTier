package app.chesstier.academy.middlegame

/** The four sections of the Middlegame area of the Academy (prancha 6g). */
enum class MiddlegameSection { Fundamentals, Imbalances, PawnStructures, PlanningCalculation }

/** The 14 typical pawn structures taught in the section "Estruturas de peões" (spec academia-literatura 3.5). */
enum class PawnStructureTopic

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
)

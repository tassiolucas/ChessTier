package app.chesstier.academy.openings

/** The five ECO volumes (A–E) of the Encyclopaedia of Chess Openings; text lives in the app strings. */
object EcoGuide {
    val letters: List<String> = listOf("A", "B", "C", "D", "E")

    /** Code range of a volume, e.g. "B00–B99". */
    fun range(letter: String): String = "${letter}00–${letter}99"
}

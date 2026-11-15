package app.chesstier.training

import app.chesstier.journey.LESSONS_PER_FLOOR

/** What a lesson asks of the player: a sequence of positions, or a short game against the floor character. */
sealed interface LessonKind {
    data class Positions(val count: Int) : LessonKind {
        init { require(count > 0) { "a lesson needs at least one position" } }
    }

    data object ShortGame : LessonKind
}

/** One lesson of a floor. [titleKey] is a string resource key; the domain never carries display text. */
data class Lesson(val id: String, val number: Int, val titleKey: String, val kind: LessonKind) {
    init {
        require(id.isNotBlank() && titleKey.isNotBlank()) { "id and titleKey must not be blank" }
        require(number in 1..LESSONS_PER_FLOOR) { "lesson number out of range: $number" }
    }

    /** String resource key of the one-line instruction shown over the board. */
    val promptKey: String get() = "lesson_${id}_prompt"

    /** Steps to finish: the positions, or the single game. */
    val size: Int
        get() = when (kind) {
            is LessonKind.Positions -> kind.count
            LessonKind.ShortGame -> 1
        }
}

/** The five lessons per opponent. The fifth is always the proof: a short game with the character. */
object LessonCatalog {
    private fun lessons(slug: String, vararg positions: Int): List<Lesson> {
        require(positions.size == LESSONS_PER_FLOOR - 1)
        val regular = positions.mapIndexed { i, count ->
            Lesson("${slug}_${i + 1}", i + 1, "lesson_${slug}_${i + 1}_title", LessonKind.Positions(count))
        }
        val proof = Lesson("${slug}_$LESSONS_PER_FLOOR", LESSONS_PER_FLOOR, "lesson_${slug}_${LESSONS_PER_FLOOR}_title", LessonKind.ShortGame)
        return regular + proof
    }

    private val byOpponent: Map<String, List<Lesson>> = mapOf(
        "sarah" to lessons("sarah", 6, 7, 5, 5),
        "raffi" to lessons("raffi", 6, 8, 7, 6),
    )

    /** Null while the opponent has no content yet (floors 3-12). */
    fun forOpponent(opponentId: String): List<Lesson>? = byOpponent[opponentId]

    fun allIds(): Set<String> = byOpponent.values.flatten().map { it.id }.toSet()
}

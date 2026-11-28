package app.chesstier.board

import app.chesstier.journey.SquareColors

/** A board mark colour with one variant per square colour, each reaching 3:1 against the square it sits on (#529). */
data class MarkColor(val onLight: Long, val onDark: Long) {
    fun on(lightSquare: Boolean): Long = if (lightSquare) onLight else onDark
}

/** Design-system colours a board palette is derived from (accent, "right" and "wrong"), as 0xAARRGGBB. */
data class FeedbackInks(val accent: Long, val good: Long, val bad: Long) {
    companion object {
        val DAY = FeedbackInks(accent = 0xFFD9661F, good = 0xFF2F7D4F, bad = 0xFFB93A2B)
        val NIGHT = FeedbackInks(accent = 0xFFF09A4E, good = 0xFF6FBF8A, bad = 0xFFE3715F)
        fun of(night: Boolean) = if (night) NIGHT else DAY
    }
}

/**
 * Highlight tokens of one board (#529): each is derived from a semantic colour and nudged in hue/lightness until it
 * reaches [BoardContrast.MIN_RATIO] against the light and the dark square of that board.
 * Semantics: last move = neutral tint of the board (origin softer than destination), hint = DS "right",
 * error = DS "wrong", selected = DS accent, possible moves = violet, check = crimson.
 */
class BoardPalette private constructor(
    val squares: SquareColors,
    val lastMoveFrom: MarkColor,
    val lastMoveTo: MarkColor,
    val hintArrow: MarkColor,
    val errorArrow: MarkColor,
    val selected: MarkColor,
    val possibleMoves: MarkColor,
    val check: MarkColor,
    /** One opaque colour for the whole hint/move arrow, whatever square it crosses, with a thin outline only where needed (#571). */
    val moveArrow: BoardContrast.ArrowInk,
    /** The review's best-move arrow (#660): the theme colour of [moveArrow], except where that is amber-like, so it never mixes with the amber arrow of the move played. */
    val bestArrow: BoardContrast.ArrowInk,
) {
    /** Every token by name, for the contrast test and the grid tool. */
    val tokens: Map<String, MarkColor> = linkedMapOf(
        "lastMoveFrom" to lastMoveFrom,
        "lastMoveTo" to lastMoveTo,
        "hintArrow" to hintArrow,
        "errorArrow" to errorArrow,
        "selected" to selected,
        "possibleMoves" to possibleMoves,
        "check" to check,
    )

    companion object {
        private const val NEUTRAL_FROM_SAT = 0.06
        private const val NEUTRAL_TO_SAT = 0.14
        private const val VIOLET_DAY = 0xFF7B5EA7
        private const val VIOLET_NIGHT = 0xFFB59BE0
        private const val CRIMSON_DAY = 0xFFC2185B
        private const val CRIMSON_NIGHT = 0xFFFF7BA6

        fun build(squares: SquareColors, night: Boolean): BoardPalette {
            val inks = FeedbackInks.of(night)
            val tint = BoardContrast.toHsl(squares.dark)
            val mid = if (night) 0.62 else 0.38
            fun token(base: Long) = MarkColor(
                onLight = BoardContrast.suggest(base, squares.light),
                onDark = BoardContrast.suggest(base, squares.dark),
            )
            val selected = token(inks.accent)
            return BoardPalette(
                squares = squares,
                lastMoveFrom = token(BoardContrast.fromHsl(tint.h, NEUTRAL_FROM_SAT, mid)),
                lastMoveTo = token(BoardContrast.fromHsl(tint.h, NEUTRAL_TO_SAT, mid)),
                hintArrow = token(inks.good),
                errorArrow = token(inks.bad),
                selected = selected,
                possibleMoves = token(if (night) VIOLET_NIGHT else VIOLET_DAY),
                check = token(if (night) CRIMSON_NIGHT else CRIMSON_DAY),
                moveArrow = BoardContrast.arrowInk(squares),
                bestArrow = BoardContrast.arrowInk(squares, avoid = listOf(selected.onLight, selected.onDark)),
            )
        }
    }
}

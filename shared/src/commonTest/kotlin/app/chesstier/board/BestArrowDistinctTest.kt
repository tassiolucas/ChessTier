package app.chesstier.board

import kotlin.test.Test
import kotlin.test.assertTrue

/** #660 (QA): in the review the best-move arrow keeps the theme colour (#571) but must stay clearly apart from the amber arrow of the move played. */
class BestArrowDistinctTest {
    @Test
    fun bestArrowIsNeverAmberLikeThePlayedArrow() {
        val failures = mutableListOf<String>()
        for ((name, night, sq) in BoardPaletteTest.allBoards()) {
            val p = BoardPalette.build(sq, night)
            for ((kind, played) in listOf("light" to p.selected.onLight, "dark" to p.selected.onDark)) {
                if (!BoardContrast.distinct(p.bestArrow.fill, played)) failures += "$name night=$night on $kind: best ${p.bestArrow.fill.toString(16)} vs played ${played.toString(16)}"
            }
        }
        assertTrue(failures.isEmpty(), "${failures.size} conflicts:\n" + failures.joinToString("\n"))
    }

    /** The theme colour is kept: wherever the unrestricted arrow was already clear of amber, the best arrow is that same colour. */
    @Test
    fun bestArrowKeepsTheThemeColourWhereItIsAlreadyApartFromAmber() {
        val changed = BoardPaletteTest.allBoards().count { (_, night, sq) -> BoardPalette.build(sq, night).let { it.bestArrow != it.moveArrow } }
        val kept = BoardPaletteTest.allBoards().filter { (_, night, sq) ->
            BoardPalette.build(sq, night).let { p -> BoardContrast.distinct(p.moveArrow.fill, p.selected.onLight) && BoardContrast.distinct(p.moveArrow.fill, p.selected.onDark) }
        }
        for ((name, night, sq) in kept) BoardPalette.build(sq, night).let { assertTrue(it.bestArrow == it.moveArrow, "$name night=$night lost its theme colour") }
        assertTrue(changed < BoardPaletteTest.allBoards().size, "not every board may change")
    }

    @Test
    fun bestArrowStillReachesThreeToOneOnBothSquares() {
        for ((name, night, sq) in BoardPaletteTest.allBoards()) {
            val ink = BoardPalette.build(sq, night).bestArrow
            for (square in listOf(sq.light, sq.dark)) assertTrue(ink.visibleRatio(square) >= BoardContrast.MIN_RATIO, "$name night=$night ${ink.visibleRatio(square)}")
        }
    }
}

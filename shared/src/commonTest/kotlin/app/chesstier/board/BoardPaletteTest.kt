package app.chesstier.board

import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.CommonBoards
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.journey.SquareColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #529: every board (common sets, the 12 tutors, the 3 app styles) gets highlight tokens with 3:1 on both its squares. */
class BoardPaletteTest {
    companion object {
        /** Squares of the app's own styles (Jornal, Clássico, Ardósia), mirrored from ChessStyles. */
        val APP_STYLES = mapOf(
            "jornal" to SquareColors(0xFFF4EBD9, 0xFFE6D8BE),
            "classico" to SquareColors(0xFFEFE2C6, 0xFFB58863),
            "ardosia" to SquareColors(0xFFE4E2DA, 0xFF8C9590),
        )

        /** Every board a player can see: name → squares by day and night. */
        fun allBoards(): List<Triple<String, Boolean, SquareColors>> = buildList {
            for (night in listOf(false, true)) {
                CommonBoardSet.entries.forEach { add(Triple("common:${it.id}", night, CommonBoards.of(it).skin.colors(night))) }
                Roster.all.forEach { add(Triple("tutor:${it.id}", night, OpponentBoards.forOpponent(it).skin.colors(night))) }
                APP_STYLES.forEach { (id, sq) -> add(Triple("style:$id", night, sq)) }
            }
        }

        /** Pairs that share a meaning on purpose (origin/destination of the same move; error arrow and check). */
        private val SAME_FAMILY = setOf("lastMoveFrom" to "lastMoveTo", "errorArrow" to "check")
        private const val MIN_HUE_GAP = 15.0
        private const val NEUTRAL_SAT = 0.2
        private const val CHROMATIC_SAT = 0.35
    }

    @Test
    fun contrastMathMatchesWcagReferenceValues() {
        assertEquals(21.0, BoardContrast.ratio(0xFF000000, 0xFFFFFFFF), 1e-9)
        assertEquals(1.0, BoardContrast.ratio(0xFF777777, 0xFF777777), 1e-9)
        assertEquals(4.54, BoardContrast.ratio(0xFF767676, 0xFFFFFFFF), 0.01) // the canonical 4.5:1 grey
    }

    @Test
    fun everyTokenReachesThreeToOneOnBothSquaresOfEveryBoard() {
        val failures = mutableListOf<String>()
        for ((name, night, sq) in allBoards()) {
            val palette = BoardPalette.build(sq, night)
            for ((token, mark) in palette.tokens) {
                val onLight = BoardContrast.ratio(mark.onLight, sq.light)
                val onDark = BoardContrast.ratio(mark.onDark, sq.dark)
                if (onLight < BoardContrast.MIN_RATIO) failures += "$name night=$night $token on light ${"%.2f".format(onLight)}:1 (suggest ${BoardContrast.suggest(mark.onLight, sq.light).toString(16)})"
                if (onDark < BoardContrast.MIN_RATIO) failures += "$name night=$night $token on dark ${"%.2f".format(onDark)}:1 (suggest ${BoardContrast.suggest(mark.onDark, sq.dark).toString(16)})"
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun tokensStayDistinctFromEachOtherOnEverySquareKind() {
        val failures = mutableListOf<String>()
        for ((name, night, sq) in allBoards()) {
            val tokens = BoardPalette.build(sq, night).tokens.toList()
            for (light in listOf(true, false)) {
                for (i in tokens.indices) for (j in i + 1 until tokens.size) {
                    val (a, ma) = tokens[i]
                    val (b, mb) = tokens[j]
                    if ((a to b) in SAME_FAMILY) continue
                    val ca = ma.on(light)
                    val cb = mb.on(light)
                    val ha = BoardContrast.toHsl(ca)
                    val hb = BoardContrast.toHsl(cb)
                    // a neutral grey reads apart from any saturated colour; otherwise 3:1 or a hue gap
                    val neutralVsColour = (ha.s < NEUTRAL_SAT && hb.s >= CHROMATIC_SAT) || (hb.s < NEUTRAL_SAT && ha.s >= CHROMATIC_SAT)
                    val apart = neutralVsColour || BoardContrast.ratio(ca, cb) >= BoardContrast.MIN_RATIO || BoardContrast.hueDistance(ca, cb) >= MIN_HUE_GAP
                    if (!apart) failures += "$name night=$night ${if (light) "light" else "dark"} square: $a≈$b"
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun semanticsFollowTheDesignSystemInsteadOfAllOrange() {
        for ((name, night, sq) in allBoards()) {
            val p = BoardPalette.build(sq, night)
            val hint = BoardContrast.toHsl(p.hintArrow.onLight)
            val error = BoardContrast.toHsl(p.errorArrow.onLight)
            // hint stays in the green family, error in the red family, last move is the least saturated token
            assertTrue(hint.h in 90.0..180.0, "$name night=$night hint hue ${hint.h}")
            assertTrue(error.h < 25.0 || error.h > 335.0, "$name night=$night error hue ${error.h}")
            assertTrue(BoardContrast.toHsl(p.lastMoveFrom.onLight).s <= BoardContrast.toHsl(p.selected.onLight).s, "$name night=$night last move not neutral")
        }
    }

    @Test
    fun suggestRotatesLightnessUntilTheColourPasses() {
        val amberOnCream = 0xFFEEC784
        val squareLight = 0xFFEFE2C6
        assertTrue(BoardContrast.ratio(amberOnCream, squareLight) < 1.5)
        val fixed = BoardContrast.suggest(amberOnCream, squareLight)
        assertTrue(BoardContrast.ratio(fixed, squareLight) >= BoardContrast.MIN_RATIO)
    }

    /** Root cause of #529: the single amber (0xEEC784) of the old BoardFeedback was never checked against the board it lands on. */
    @Test
    fun legacyFixedAmberLastMoveFailsOnMostBoards() {
        val legacy = 0xFFEEC784
        val boards = allBoards()
        val failing = boards.filter { (_, _, sq) -> BoardContrast.ratio(legacy, sq.light) < 3.0 || BoardContrast.ratio(legacy, sq.dark) < 3.0 }
        assertTrue(failing.size > boards.size * 3 / 4, "legacy amber fails on ${failing.size}/${boards.size} boards")
        val tinteiro = CommonBoards.of(CommonBoardSet.TINTEIRO).skin.day
        assertTrue(BoardContrast.ratio(legacy, tinteiro.light) < 1.5, "amber vanishes on the Tinteiro light square")
    }

    /** #571: the hint/move arrow is ONE opaque colour per board theme; each square sees 3:1 from the fill (or, where no single colour can, from its thin outline). */
    @Test
    fun moveArrowIsOneOpaqueColourWithThreeToOneOnBothSquaresOfEveryTheme() {
        val failures = mutableListOf<String>()
        for ((name, night, sq) in allBoards()) {
            val ink = BoardPalette.build(sq, night).moveArrow
            if (ink.fill ushr 24 != 0xFFL || (ink.outline != null && ink.outline ushr 24 != 0xFFL)) failures += "$name night=$night arrow not opaque"
            for ((kind, square) in listOf("light" to sq.light, "dark" to sq.dark)) {
                val seen = ink.visibleRatio(square)
                if (seen < BoardContrast.MIN_RATIO) failures += "$name night=$night arrow on $kind ${"%.2f".format(seen)}:1"
            }
            if (ink.outline != null && BoardContrast.ratio(ink.fill, ink.outline) < BoardContrast.MIN_RATIO) failures += "$name night=$night outline too close to fill"
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    /** Where a single colour can reach 3:1 on both squares, the arrow has no outline; the fill alone does it. */
    @Test
    fun moveArrowNeedsNoOutlineWhenOneColourReachesBothSquares() {
        val failures = mutableListOf<String>()
        for ((name, night, sq) in allBoards()) {
            val ink = BoardPalette.build(sq, night).moveArrow
            if (ink.outline == null && (BoardContrast.ratio(ink.fill, sq.light) < 3.0 || BoardContrast.ratio(ink.fill, sq.dark) < 3.0)) failures += "$name night=$night"
        }
        assertTrue(failures.isEmpty(), failures.joinToString())
    }

    @Test
    fun moveArrowContrastsWithTheMajorityColourAtLeastAsMuchAsTheOldGreen() {
        val failures = mutableListOf<String>()
        for ((name, night, sq) in allBoards()) {
            val major = BoardContrast.majority(sq)
            val p = BoardPalette.build(sq, night)
            val best = BoardContrast.ratio(p.moveArrow.fill, major)
            val old = maxOf(BoardContrast.ratio(p.hintArrow.onLight, major), BoardContrast.ratio(p.hintArrow.onDark, major))
            // boards that need an outline are limited by feasibility; the rest must beat the old green
            if (p.moveArrow.outline == null && best + 1e-9 < old) failures += "$name night=$night arrow ${"%.2f".format(best)} < old green ${"%.2f".format(old)} vs majority"
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun majorityIsTheAverageOfTheTwoSquares() {
        assertEquals(0xFF7F7F7F, BoardContrast.majority(SquareColors(0xFFFFFFFF, 0xFF000000)))
    }
}

package app.chesstier

import androidx.compose.ui.graphics.toArgb
import app.chesstier.board.FeedbackInks
import app.chesstier.ui.ChessStyles
import app.chesstier.ui.DayColors
import app.chesstier.ui.NightColors
import app.chesstier.ui.bad
import app.chesstier.ui.good
import kotlin.test.Test
import kotlin.test.assertEquals

/** The board palette derives from the design-system colours; this keeps the mirrored constants from drifting (#529). */
class BoardPaletteInksTest {
    private fun Int.rgb() = toLong() and 0xFFFFFFFFL

    @Test
    fun feedbackInksMatchTheDesignSystem() {
        assertEquals(FeedbackInks.DAY, FeedbackInks(DayColors.accent.toArgb().rgb(), DayColors.good.toArgb().rgb(), DayColors.bad.toArgb().rgb()))
        assertEquals(FeedbackInks.NIGHT, FeedbackInks(NightColors.accent.toArgb().rgb(), NightColors.good.toArgb().rgb(), NightColors.bad.toArgb().rgb()))
    }

    @Test
    fun appStyleSquaresMatchTheOnesTheSharedContrastTestChecks() {
        val expected = mapOf(
            "jornal" to (0xFFF4EBD9 to 0xFFE6D8BE),
            "classico" to (0xFFEFE2C6 to 0xFFB58863),
            "ardosia" to (0xFFE4E2DA to 0xFF8C9590),
        )
        for (style in ChessStyles.all) {
            val (light, dark) = expected.getValue(style.id)
            assertEquals(light, style.board.light.toArgb().rgb(), style.id)
            assertEquals(dark, style.board.dark.toArgb().rgb(), style.id)
        }
        assertEquals(expected.keys, ChessStyles.all.map { it.id }.toSet())
    }
}

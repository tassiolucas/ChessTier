package app.chesstier.lessons

import app.chesstier.insight.PieceType
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleSession
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * AC-AUL-46 (#968): in the lessons that mix pieces (Sarah 1: rook, bishop, queen; Sarah 2: knight, king, pawn) the error
 * help speaks of the piece of the position, never of another one. QA of #967: a wrong move on a king position showed
 * "Quase. Lembre: o cavalo pula em L, o rei anda uma casa e o peão vai para a frente."
 */
class ErrorHelpFollowsThePieceTest {
    private class Row(val id: String, val fen: String, val uci: String, val tag: String)

    private val rows = File("../composeApp/src/commonMain/composeResources/files/lessons/floor-01-built.tsv").readLines()
        .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }.map { Row(it[0], it[1], it[2], it[4]) }

    private val strings: Map<String, String> = Regex("""<string name="([^"]+)">([^<]*)</string>""")
        .findAll(File("../composeApp/src/commonMain/composeResources/values/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    private fun session(r: Row) = PuzzleSession.of(Puzzle(r.id, r.fen, listOf(r.uci), 400, emptySet()))!!

    private fun themed(theme: LessonTheme) = rows.filter { r -> r.tag in theme.lichess }

    @Test fun ac_aul_46_the_help_of_each_position_is_the_help_of_its_own_piece() {
        for (theme in listOf(LessonTheme.PIECE_LINES, LessonTheme.KNIGHT_MOVES)) {
            val positions = themed(theme)
            assertTrue(positions.isNotEmpty(), "no positions for $theme")
            val bad = positions.mapNotNull { r ->
                val s = session(r)
                val mover = PieceType.entries.first { it.letter == s.expectedPiece() }
                val got = LessonPieceHelp.forPiece(theme, s.expectedPiece())
                if (got != mover) "${r.id}: moves a $mover, help is for $got" else null
            }
            assertTrue(bad.isEmpty(), bad.joinToString("\n"))
        }
    }

    @Test fun ac_aul_46_a_king_position_never_gets_the_knight_line() {
        val king = themed(LessonTheme.KNIGHT_MOVES).first { session(it).expectedPiece() == 'k' }
        val help = LessonPieceHelp.forPiece(LessonTheme.KNIGHT_MOVES, session(king).expectedPiece())
        assertEquals(PieceType.KING, help)
        for (variant in 1..2) {
            val text = strings.getValue("fs_challenge_line_miss_king_$variant")
            assertTrue(!text.contains("cavalo", true) && !text.contains("peão", true), text)
        }
    }

    @Test fun ac_aul_46_themes_that_are_not_about_pieces_keep_the_lesson_line() {
        assertNull(LessonPieceHelp.forPiece(LessonTheme.LOOSE_PIECE, 'k'))
        assertNull(LessonPieceHelp.forPiece(LessonTheme.PROMOTION, 'p'))
        assertNull(LessonPieceHelp.forPiece(LessonTheme.PIECE_LINES, null))
    }

    @Test fun ac_aul_46_every_piece_of_the_two_lessons_has_two_error_lines_of_its_own() {
        for (p in listOf("rook", "bishop", "queen", "knight", "king", "pawn")) {
            assertTrue("fs_challenge_line_miss_${p}_1" in strings && "fs_challenge_line_miss_${p}_2" in strings, p)
        }
    }
}

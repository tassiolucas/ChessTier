package app.chesstier.lessons

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.journey.Roster
import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * AC-AUL-37 (issue #800): every puzzle a lesson opens exercises the theme of its title, judged with the chess rules
 * ([ThemeRules]) on the position the facade really draws, and no theme falls back to "any puzzle".
 */
class LessonPuzzlesFollowThemeTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"
    private val packs = mutableMapOf<Int, LessonPack?>()

    private fun pack(floor: Int): LessonPack? = packs.getOrPut(floor) {
        val tag = floor.toString().padStart(2, '0')
        fun read(name: String) = File(dir + name).takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }
        read("floor-$tag.tsv")?.let { main -> read("floor-$tag-built.tsv")?.let { main + it } ?: main }
    }

    private fun floorOf(trail: TutorLessons) = Roster.all.first { it.id == trail.tutorId }.floor

    private fun facade() = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { pack(it) }, visualPause = false)
        .also { runBlocking { it.initialize(); it.onDevShake(); it.confirmDevMode() } }

    private val puzzleStops = TutorLessons.all.flatMap { t ->
        t.lessons.mapNotNull { l -> (l.kind as? LessonFormat.Puzzles)?.let { Triple(t, l, it) } }
    }

    private class Drawn(val label: String, val theme: LessonTheme, val fen: String, val solution: List<String>, val tags: Set<String>, val userWhite: Boolean, val lead: app.chesstier.puzzle.PuzzleLead?)

    /** Draws every position of every puzzle stop the way the lesson screen does, once per stop. */
    private val drawn: List<Drawn> by lazy {
        runBlocking {
            val facades = HashMap<String, TrainingFacade>() // one per tutor: building a facade is the slow part
            puzzleStops.flatMap { (trail, stop, kind) ->
                val full = assertNotNull(pack(floorOf(trail)), "${trail.tutorId}: no pack")
                val facade = facades.getOrPut(trail.tutorId) { facade() }
                (1..kind.positions).map { n ->
                    val label = "${trail.tutorId}/${stop.number} '${stop.name}' position $n"
                    assertTrue(facade.startTrailPuzzle(stop, trail), "$label: nothing to draw (the stop must not borrow from other themes)")
                    val run = assertNotNull(facade.puzzleRun.value, label)
                    val position = assertNotNull(full.positions.firstOrNull { it.id == run.puzzleId }, "$label: ${run.puzzleId} is not a position of the floor pack")
                    facade.endPuzzle()
                    Drawn(label, kind.theme, run.fen, position.solution, position.themes, run.userWhite, position.lead)
                }
            }
        }
    }

    @Test fun everyDrawnPositionSatisfiesTheThemeOfItsTitle() {
        val wrong = drawn.mapNotNull { d ->
            val why = if (d.theme in ThemeRules.ruled) ThemeRules.violation(d.theme, d.fen, d.solution, d.lead)
            else if (d.tags.none { it in d.theme.lichess }) "tags ${d.tags} do not carry ${d.theme.lichess}" else null
            why?.let { "${d.label} [${d.theme}] ${d.fen} ${d.solution.first()}: $it" }
        }
        assertTrue(wrong.isEmpty(), "${wrong.size} of ${drawn.size} positions are off-theme:\n" + wrong.take(15).joinToString("\n"))
    }

    @Test fun noThemeIsLeftWithoutAnyBankTagToDrawFrom() {
        val open = LessonTheme.entries.filter { t -> puzzleStops.any { it.third.theme == t } && t.lichess.isEmpty() }
        assertTrue(open.isEmpty(), "themes that would draw any position: $open")
    }

    @Test fun everyStopHasAtLeastAsManyPositionsOfItsThemeAsItAsks() {
        val short = puzzleStops.mapNotNull { (trail, stop, kind) ->
            val have = pack(floorOf(trail))!!.positions.count { p -> p.themes.any { it in kind.theme.lichess } }
            "${trail.tutorId}/${stop.number} ${kind.theme}: has $have, asks ${kind.positions}".takeIf { have < kind.positions }
        }
        assertTrue(short.isEmpty(), "themes without a bank for the stop:\n" + short.joinToString("\n"))
    }

    @Test fun sarahPlaysWhiteOnEveryPosition() {
        val black = drawn.filter { it.label.startsWith("sarah/") && !it.userWhite }
        assertTrue(black.isEmpty(), "board flipped for: " + black.take(10).joinToString { it.label })
    }

    @Test fun sarahKnightStopTeachesKnightKingAndPawnIncludingTheDiagonalCapture() {
        val moves = sarah(LessonTheme.KNIGHT_MOVES).map { ChessGame.fromFen(it.fen).let { g -> g.pieceAt(Move.fromUci(it.solution.first())!!.from)!!.lowercaseChar() } }
        assertEquals(setOf('n', 'k', 'p'), moves.toSet(), "pieces moved: $moves")
        val diagonal = sarah(LessonTheme.KNIGHT_MOVES).count {
            val m = Move.fromUci(it.solution.first())!!
            ChessGame.fromFen(it.fen).pieceAt(m.from)!!.lowercaseChar() == 'p' && m.from[0] != m.to[0]
        }
        assertTrue(diagonal >= 3, "pawn diagonal captures: $diagonal")
    }

    @Test fun sarahLinesStopTeachesRookBishopAndQueen() {
        val moved = sarah(LessonTheme.PIECE_LINES).map { ChessGame.fromFen(it.fen).pieceAt(Move.fromUci(it.solution.first())!!.from)!!.lowercaseChar() }
        assertEquals(setOf('r', 'b', 'q'), moved.toSet(), "pieces moved: $moved")
        assertTrue(moved.groupingBy { it }.eachCount().values.all { it >= 3 }, "each piece at least 3 times: $moved")
    }

    @Test fun sarahEscapeStopCoversTheThreeWaysOut() {
        val ways = sarah(LessonTheme.ESCAPE_CHECK).map {
            val g = ChessGame.fromFen(it.fen)
            val m = Move.fromUci(it.solution.first())!!
            val k = g.pieceAt(m.from)!!.lowercaseChar() == 'k'
            when { g.pieceAt(m.to) != null -> "capture"; k -> "flee"; else -> "block" }
        }
        assertEquals(setOf("flee", "block", "capture"), ways.toSet(), "ways: $ways")
        assertTrue(ways.groupingBy { it }.eachCount().values.all { it >= 4 }, "each way at least 4 times: $ways")
    }

    @Test fun sarahEscapePositionsHaveASingleLegalAnswer() {
        val loose = sarah(LessonTheme.ESCAPE_CHECK).filter { ChessGame.fromFen(it.fen).legalMoves().size != 1 }
        assertTrue(loose.isEmpty(), "more than one way out: " + loose.joinToString { it.label })
    }

    @Test fun sarahProtectPositionsHaveASingleSavingMove() {
        val loose = sarah(LessonTheme.PROTECT_PIECE).filter { ThemeRules.savingMoves(ChessGame.fromFen(it.fen)).map(Move::uci) != listOf(it.solution.first()) }
        assertTrue(loose.isEmpty(), "not exactly one saving move: " + loose.joinToString { "${it.label} ${it.fen}" })
    }

    @Test fun sarahPositionsAreDistinctAcrossStops() {
        val sarahDrawn = drawn.filter { it.label.startsWith("sarah/") }
        assertEquals(sarahDrawn.size, sarahDrawn.map { it.fen }.toSet().size, "a position repeats between stops")
    }

    @Test fun aThemeWithoutPositionsOpensNothingInsteadOfAnyPuzzle() = runBlocking {
        val bank = PuzzleBank((1..20).map { Puzzle("m$it", "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1", listOf("a1a8"), 800 + it, setOf(Concept.CHECKMATE, Concept.CAPTURES_HANGING)) })
        val bare = TrainingFacade(board = MockChessnutBoard(), random = Random(1), puzzleBank = bank, lessonPacks = { null }, visualPause = false)
            .also { it.initialize(); it.onDevShake(); it.confirmDevMode() }
        for (stop in TutorLessons.SARAH.lessons.filter { it.kind is LessonFormat.Puzzles }) {
            assertFalse(bare.startTrailPuzzle(stop, TutorLessons.SARAH), "stop ${stop.number} drew from the general bank")
        }
    }

    private fun sarah(theme: LessonTheme) = drawn.filter { it.label.startsWith("sarah/") && it.theme == theme }
}

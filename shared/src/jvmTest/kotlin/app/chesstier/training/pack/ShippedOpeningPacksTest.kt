package app.chesstier.training.pack

import app.chesstier.academy.openings.LineTrainer
import app.chesstier.chess.ChessGame
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val packsDir = File("../composeApp/src/commonMain/composeResources/files/training/openings")

/** A move written in prose with Portuguese piece letters ("Cf6", "Cbd2", "Bxc3+"), or a pawn capture ("dxc6"). */
private val PIECE_MOVE = Regex("""\b[RDTBC][a-h]?[1-8]?x?[a-h][1-8][+#]?""")
private val PAWN_CAPTURE = Regex("""\b[a-h]x[a-h][1-8]\b""")
private val PT_TO_EN = mapOf('R' to 'K', 'D' to 'Q', 'T' to 'R', 'B' to 'B', 'C' to 'N')

/** English SAN of every move cited in [text]; plain pawn pushes ("e4") are indistinguishable from squares and are not cited. */
private fun citedMoves(text: String): List<String> =
    PIECE_MOVE.findAll(text).map { PT_TO_EN.getValue(it.value[0]) + it.value.drop(1).trimEnd('+', '#') }.toList() +
        PAWN_CAPTURE.findAll(text).map { it.value }.toList()

/** positions[i] is the board before move i; the last entry is the board after the whole line. */
private fun positions(line: PackLine): List<ChessGame> {
    val game = ChessGame.fromFen(line.startFen ?: ChessGame.STARTING_FEN)
    val out = mutableListOf(game.copy())
    line.moves.forEachIndexed { i, m ->
        val move = assertNotNull(game.parseMove(m.san), "${line.id}: illegal ${m.san} at ply ${i + 1}")
        assertTrue(game.applyMove(move))
        out += game.copy()
    }
    return out
}

/** Every shipped opening pack must parse, pass the content gate and explain each student move. */
class ShippedOpeningPacksTest {
    private val packs by lazy {
        val files = packsDir.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }
        files.map { it.name to assertNotNull(TrainingPackReader.parse(it.readText()), "${it.name} does not parse") }
    }

    @Test fun thereAreAtLeastElevenPacks() = assertTrue(packs.size >= 11)

    /** The Academy has no character: pack texts use a neutral voice, with no "Sarah" and no first person ("eu", "me", "comigo"). */
    @Test fun packTextsHaveNoCharacterNorFirstPerson() {
        val forbidden = Regex("""\b(sarah|eu|me|comigo)\b""", RegexOption.IGNORE_CASE)
        val problems = packs.flatMap { (_, p) ->
            val texts = listOf("title" to p.title, "intro.why" to p.intro.why, "intro.plan" to p.intro.plan) +
                p.lines.flatMap { line ->
                    listOf("${line.id} name" to line.name) + line.moves.flatMapIndexed { i, m ->
                        listOf("${line.id} ply ${i + 1} why" to m.why, "${line.id} ply ${i + 1} plan" to m.plan, "${line.id} ply ${i + 1} reply" to m.reply)
                    }
                }
            texts.mapNotNull { (where, text) -> text?.takeIf { forbidden.containsMatchIn(it) }?.let { "${p.id} $where: '$it'" } }
        }
        assertEquals(emptyList(), problems)
    }

    @Test fun fileNameMatchesPackId() = packs.forEach { (name, p) -> assertEquals("${p.id}.json", name) }

    @Test fun everyPackPassesTheContentGate() = assertEquals(emptyList(), packs.flatMap { TrainingPackCheck.problems(it.second) })

    @Test fun everyStudentMoveBecomesACardWithWhy() = packs.forEach { (_, p) ->
        val cards = TrainingCards.of(p)
        assertTrue(cards.isNotEmpty(), p.id)
        assertTrue(cards.all { it.why.length >= 20 }, p.id)
    }

    @Test fun everyPackRunsInTheLineTrainer() = packs.forEach { (_, p) ->
        val ficha = assertNotNull(p.toFicha(), p.id)
        assertNotNull(LineTrainer.of(ficha, ficha.side), p.id)
    }

    @Test fun noPackHasTwoLinesWithTheSameMoves() = packs.forEach { (_, p) ->
        val sameMoves = p.lines.groupBy { line ->
            val game = ChessGame.fromFen(line.startFen ?: ChessGame.STARTING_FEN)
            line.startFen to line.moves.map { m -> game.parseMove(m.san)?.also { game.applyMove(it) }?.uci() }
        }.values.filter { it.size > 1 }.map { group -> group.map { it.id } }
        assertEquals(emptyList(), sameMoves, "${p.id}: lines with identical moves")
    }

    /**
     * Simple guard against text that describes another line: every move cited in prose must be legal on the board the text is about.
     * why: before or after the student's move. plan: any board from there to the end of the line (plans look ahead). reply: after it, with the opponent to move. Intro: any position of the pack.
     */
    @Test fun movesCitedInTheTextAreLegalInThatPosition() {
        val problems = mutableListOf<String>()
        fun check(where: String, text: String?, boards: List<ChessGame>) {
            citedMoves(text.orEmpty()).filter { san -> boards.none { it.parseMove(san) != null } }
                .forEach { san -> problems += "$where cites $san, not legal there: '$text'" }
        }
        packs.forEach { (_, p) ->
            val all = p.lines.map { positions(it) }
            check("${p.id} intro.why", p.intro.why, all.flatten())
            check("${p.id} intro.plan", p.intro.plan, all.flatten())
            p.lines.forEachIndexed { li, line ->
                val boards = all[li]
                line.moves.forEachIndexed { i, m ->
                    val at = "${p.id}/${line.id} ply ${i + 1} (${m.san})"
                    check("$at why", m.why, listOf(boards[i], boards[i + 1]))
                    check("$at plan", m.plan, boards.drop(i))
                    check("$at reply", m.reply, listOf(boards[i + 1]))
                }
            }
        }
        assertEquals(emptyList(), problems)
    }

    /**
     * A reply announces the opponent's answer, so when it cites a move it must be the very next move of its own line.
     * Lines that diverge from a shared prefix must not inherit a reply that describes the other branch.
     */
    @Test fun aReplyThatCitesAMoveCitesTheNextMoveOfItsLine() {
        // "para f3" / "em e4" name a square, not a pawn push
        val pawnPush = Regex("""(?<!\bpara |\bem |\bde |\bcasa )\b[a-h][1-8]\b""")
        val problems = mutableListOf<String>()
        packs.forEach { (_, p) ->
            p.lines.forEach { line ->
                val boards = positions(line)
                line.moves.forEachIndexed { i, m ->
                    val reply = m.reply ?: return@forEachIndexed
                    val next = line.moves.getOrNull(i + 1)?.san?.trimEnd('+', '#') ?: return@forEachIndexed
                    val at = "${p.id}/${line.id} ply ${i + 1} (${m.san})"
                    val cited = citedMoves(reply).toMutableList()
                    // a pawn push is written like a square: count it only when it is legal there as a pawn move
                    pawnPush.findAll(reply).map { it.value }
                        .filter { push -> boards[i + 1].parseMove(push) != null && cited.none { c -> c.endsWith(push) } }
                        .forEach { cited += it }
                    if (cited.isNotEmpty() && next !in cited)
                        problems += "$at: reply cites $cited but the line continues with $next: '$reply'"
                }
            }
        }
        assertEquals(emptyList(), problems)
    }
}

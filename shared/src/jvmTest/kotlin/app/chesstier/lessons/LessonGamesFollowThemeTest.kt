package app.chesstier.lessons

import app.chesstier.chess.ChessGame
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.WriterContext
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-AUL-38 (issue #800, follow-up): for each tutor, the short games start from a position where the theme of their title
 * is in play (judged on the board, not on a label), the full games name an opening the app knows, and what the tutor says
 * on opening each game speaks of the title. One test per tutor.
 */
class LessonGamesFollowThemeTest {
    private val values = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9)

    private class B(val fen: String) {
        val g = ChessGame.fromFen(fen)
        val pieces: List<Triple<Int, Int, Char>> = (0..7).flatMap { f -> (0..7).mapNotNull { r -> g.pieceAt("${'a' + f}${r + 1}")?.let { Triple(f, r, it) } } }
        fun of(c: Char) = pieces.filter { it.third == c }
        fun kinds() = pieces.map { it.third.lowercaseChar() }.toSet()
        fun side(white: Boolean) = pieces.filter { it.third.isUpperCase() == white }
        fun king(white: Boolean) = side(white).first { it.third.lowercaseChar() == 'k' }
        fun pawns(white: Boolean) = side(white).filter { it.third.lowercaseChar() == 'p' }
        fun count(white: Boolean, kind: Char) = side(white).count { it.third.lowercaseChar() == kind }
        fun lightSquare(f: Int, r: Int) = (f + r) % 2 == 1
    }

    private fun mat(b: B, white: Boolean) = b.side(white).sumOf { values[it.third.lowercaseChar()] ?: 0 }
    private fun v(cond: Boolean, why: String): String? = if (cond) null else why
    private fun onlyKinds(b: B, allowed: String, need: String = "") =
        v(b.kinds().all { it in allowed } && need.all { it in b.kinds() }, "pieces ${b.kinds()} are not only $allowed with $need")

    /** A capture of a piece worth as much as the capturer: the trade is on the board. */
    private fun tradeAvailable(b: B) = b.g.legalMoves().any { m ->
        val victim = b.g.pieceAt(m.to) ?: return@any false
        val mover = b.g.pieceAt(m.from)!!
        (values[victim.lowercaseChar()] ?: 0) == (values[mover.lowercaseChar()] ?: 0) && mover.lowercaseChar() != 'p'
    }

    /** White gives up the exchange: a rook takes a minor piece that is guarded. */
    private fun exchangeSacrifice(b: B) = b.g.legalMoves().any { m ->
        val victim = b.g.pieceAt(m.to)?.lowercaseChar() ?: return@any false
        b.g.pieceAt(m.from)!!.lowercaseChar() == 'r' && victim in "nb" && b.g.copy().also { it.applyMove(m) }.legalMoves().any { it.to == m.to }
    }

    private fun isolated(b: B, white: Boolean, file: Int) =
        b.pawns(white).any { it.first == file } && b.pawns(white).none { abs(it.first - file) == 1 }

    private fun queenFork(b: B) = b.g.legalMoves().any { m ->
        b.g.pieceAt(m.from)!!.lowercaseChar() == 'q' && ThemeRules.violation(LessonTheme.FORK, b.fen, listOf(m.uci())) == null
    }

    private fun lonePassed(b: B, white: Boolean): Boolean = b.pawns(white).any { p ->
        b.pawns(!white).none { abs(it.first - p.first) <= 1 && (if (white) it.second > p.second else it.second < p.second) }
    }

    /** (tutor, stop) -> why the start position does not exercise the title (null: it does). */
    private val rules: Map<Pair<String, Int>, (B) -> String?> = mapOf(
        ("sarah" to 9) to { b -> v(mat(b, true) - mat(b, false) == 3 && b.g.legalMoves().any { b.g.pieceAt(it.to) != null }, "a knight up with a capture to weigh") },
        ("sarah" to 10) to { b -> v(b.g.legalMoves().any { it.uci() == "e1g1" } && ChessGame.fromFen(b.fen.replace(" w ", " b ")).legalMoves().any { it.uci() == "e8g8" }, "both kings can castle") },
        ("sarah" to 11) to { b -> onlyKinds(b, "kq", "q") ?: v(b.g.legalMoves().any { m -> b.g.copy().also { it.applyMove(m) }.isStalemate() } && b.g.legalMoves().any { m -> !b.g.copy().also { it.applyMove(m) }.isStalemate() }, "a stalemating move to avoid and safe moves") },
        ("sarah" to 12) to { b -> onlyKinds(b, "kq", "q") },
        ("raffi" to 9) to { b -> onlyKinds(b, "kr", "r") },
        ("raffi" to 10) to { b ->
            val p = b.pawns(true).singleOrNull(); val k = b.king(false)
            onlyKinds(b, "kp", "p") ?: if (p == null) "one white pawn" else v(maxOf(abs(k.first - p.first), 7 - k.second) > 7 - p.second, "the black king is inside the pawn's square")
        },
        ("raffi" to 11) to { b -> v(queenFork(b), "the queen has a double attack to find") },
        ("raffi" to 12) to { b -> v(mat(b, true) - mat(b, false) >= 3 && tradeAvailable(b), "a piece up with a trade available") },
        ("vitor" to 9) to { b ->
            val n = b.of('N').firstOrNull { it.second in 4..5 }
            if (n == null) "no white knight on the 5th or 6th rank" else v(
                b.pawns(false).none { abs(it.first - n.first) == 1 } && b.pawns(true).any { abs(it.first - n.first) == 1 && it.second == n.second - 1 },
                "the knight can be kicked by a pawn or has no pawn support",
            )
        },
        ("vitor" to 10) to { b -> v((b.king(true).first <= 2 && b.king(false).first >= 5) || (b.king(true).first >= 5 && b.king(false).first <= 2), "kings castled on opposite wings") },
        ("vitor" to 11) to { b ->
            val p = b.pawns(true).singleOrNull(); val k = b.king(true); val e = b.king(false)
            onlyKinds(b, "krp", "r") ?: if (p == null) "one white pawn" else v(p.second == 6 && k.second == 7 && abs(k.first - p.first) <= 1 && abs(e.first - p.first) >= 2, "pawn on the 7th, king in front, enemy king cut off")
        },
        ("vitor" to 12) to { b -> v(b.kinds().all { it in "kpbn" } && (b.count(true, 'b') == 1 && b.count(false, 'n') == 1 && b.count(true, 'n') == 0 && b.count(false, 'b') == 0), "bishop against knight") },
        ("kamila" to 9) to { b -> v(b.pawns(true).let { w -> w.any { c -> c.second == 4 && w.any { d -> d.first == c.first - 1 && d.second == 3 } && w.any { e -> e.first == c.first - 2 && e.second == 2 } } } && b.pawns(false).any { it.second == 4 }, "a white pawn chain of three reaching the 5th rank against black pawns") },
        ("kamila" to 10) to { b -> v(b.pawns(true).none { it.first == 2 } && b.pawns(false).any { it.first == 2 } && b.pawns(true).count { it.first <= 2 } < b.pawns(false).count { it.first <= 2 } && b.pawns(true).any { it.first == 3 } && b.pawns(false).any { it.first == 3 }, "Carlsbad: no white c-pawn, d4 against d5, fewer white pawns on the queenside") },
        ("kamila" to 11) to { b ->
            val w = b.of('B').singleOrNull(); val k = b.of('b').singleOrNull()
            onlyKinds(b, "kpb", "b") ?: if (w == null || k == null) "one bishop each" else v(b.lightSquare(w.first, w.second) != b.lightSquare(k.first, k.second) && b.pawns(true).size > b.pawns(false).size, "opposite-coloured bishops and a pawn more")
        },
        ("kamila" to 12) to { b -> onlyKinds(b, "kpr", "r") ?: v(b.of('R').all { r -> b.pawns(true).none { it.first == r.first } && b.pawns(false).none { it.first == r.first } } && b.of('r').all { it.second == 7 }, "white rook on an open file against a black rook stuck on its back rank") },
        ("laura" to 9) to { b -> v(isolated(b, true, 3), "white has an isolated d-pawn") },
        ("laura" to 10) to { b -> v(isolated(b, false, 3) && b.g.pieceAt("d4") == null, "black has an isolated d-pawn and d4 is free to blockade") },
        ("laura" to 11) to { b -> onlyKinds(b, "kqp", "q") ?: v(b.count(true, 'q') == 1 && b.count(false, 'q') == 1 && b.pawns(true).size > b.pawns(false).size, "queen ending a pawn up") },
        ("laura" to 12) to { b -> onlyKinds(b, "kpr", "r") ?: v(listOf(true, false).all { s -> b.pawns(s).any { it.first <= 3 } && b.pawns(s).any { it.first >= 4 } }, "pawns on both wings for both sides") },
        ("thiele" to 9) to { b -> onlyKinds(b, "kpr", "r") ?: v(b.pawns(false).count { p -> b.pawns(false).none { abs(it.first - p.first) == 1 } } >= 2, "black has two isolated pawns") },
        ("thiele" to 10) to { b -> v(lonePassed(b, false) && b.count(true, 'n') == 1 && b.pieces.none { it.third in "NBQRnbqr" && it.third != 'N' }, "a black passed pawn and a white knight to blockade it") },
        ("thiele" to 11) to { b -> v(exchangeSacrifice(b), "a rook can take a guarded minor piece (exchange sacrifice)") },
        ("thiele" to 12) to { b -> onlyKinds(b, "kqr", "qr") },
        ("igor" to 9) to { b -> v(b.pieces.none { it.third.lowercaseChar() in "qr" } && b.side(false).none { it.third.lowercaseChar() in "nb" } && b.side(true).count { it.third.lowercaseChar() in "nb" } >= 2, "two minor pieces against pawns only") },
        ("igor" to 10) to { b -> v(exchangeSacrifice(b), "a rook can take a guarded minor piece (positional exchange sacrifice)") },
        ("igor" to 11) to { b -> onlyKinds(b, "kpr", "r") ?: v(b.pawns(true).size < b.pawns(false).size, "a pawn down in a rook ending") },
        ("igor" to 12) to { b -> v(mat(b, true) < mat(b, false) && mat(b, false) - mat(b, true) <= 2 && b.pieces.size >= 20, "a pawn down in a middlegame") },
        ("raphael" to 9) to { b -> onlyKinds(b, "kpb", "b") ?: v(b.of('B').size == 1 && b.of('b').size == 1 && b.lightSquare(b.of('B')[0].first, b.of('B')[0].second) == b.lightSquare(b.of('b')[0].first, b.of('b')[0].second), "bishops on the same colour") },
        ("raphael" to 10) to { b -> v(mat(b, true) < mat(b, false) && b.pieces.size <= 6, "white is behind in material in an endgame (a fortress to build)") },
        ("raphael" to 11) to { b -> v(mat(b, false) - mat(b, true) in 1..4 && b.pieces.size >= 20, "one pawn down in a middlegame (compensation to find)") },
        ("raphael" to 12) to { b -> onlyKinds(b, "kqp", "q") ?: v(b.count(true, 'q') == 1 && b.count(false, 'q') == 1, "queen ending") },
        ("fabiano" to 9) to { b -> onlyKinds(b, "kp", "p") ?: v(b.pawns(true).size == b.pawns(false).size + 1, "one pawn more in a pawn ending") },
        ("fabiano" to 10) to { b -> v(abs(mat(b, true) - mat(b, false)) <= 1 && tradeAvailable(b) && b.pieces.size >= 20, "balanced middlegame with a trade on the board") },
        ("fabiano" to 11) to { b -> v(mat(b, false) > mat(b, true) && b.pieces.size <= 6, "white is losing a simple ending and has a draw to find") },
        ("fabiano" to 12) to { b -> v(b.g.legalMoves().any { m -> b.g.pieceAt(m.to)?.lowercaseChar() == 'p' && b.g.pieceAt(m.from)!!.lowercaseChar() in "bn" && b.g.copy().also { it.applyMove(m) }.inCheck() }, "a minor-piece sacrifice with check on the king's pawns") },
        ("carol" to 9) to { b -> onlyKinds(b, "kp", "p") ?: v(b.pawns(true).size == 1 && b.pawns(false).isEmpty() && b.king(true).first == b.pawns(true)[0].first && b.king(true).second > b.pawns(true)[0].second, "the white king stands in front of the pawn") },
        ("carol" to 10) to { b -> v(b.g.legalMoves().isNotEmpty(), "a position to play") },
        ("carol" to 11) to { b -> v(listOf('N' to 1, 'B' to 2).count { (kind, f) -> b.of(kind).any { it.first == f && it.second == 0 } } + b.of('B').count { it.first == 5 && it.second == 0 } >= 3 && b.g.castling.contains('K'), "white minor pieces still at home and castling ahead") },
        ("carol" to 12) to { b -> v(mat(b, true) - mat(b, false) >= 3, "a piece up") },
        ("roberto" to 9) to { b -> v(b.of('R').any { r -> b.pawns(true).none { it.first == r.first } && b.pawns(false).none { it.first == r.first } }, "a white rook on an open file") },
        ("roberto" to 10) to { b -> v(b.g.legalMoves().any { m -> b.g.pieceAt(m.from)!!.lowercaseChar() == 'r' && m.to[1] == '7' } && b.pawns(false).count { it.second == 6 } >= 2, "a white rook can go to the 7th where black pawns stand") },
        ("roberto" to 11) to { b -> onlyKinds(b, "kp", "p") ?: v(KpkSolver.winningMoves(b.g) != null, "king and pawn against king, won with correct play") },
        ("roberto" to 12) to { b -> onlyKinds(b, "kqn", "qn") ?: v(b.count(true, 'q') == 1 && b.count(false, 'n') == 1, "queen against a lone knight") },
        ("lygia" to 9) to { b -> v(isolated(b, false, 3) && b.g.pieceAt("d4") == null, "black has an isolated d-pawn and d4 is free to blockade") },
        ("lygia" to 10) to { b ->
            fun good(white: Boolean): Boolean? {
                val bishop = b.side(white).filter { it.third.lowercaseChar() == 'b' }.singleOrNull() ?: return null
                val same = b.pawns(white).count { b.lightSquare(it.first, it.second) == b.lightSquare(bishop.first, bishop.second) }
                return same < b.pawns(white).size - same
            }
            v(good(true) == true && good(false) == false, "white's bishop is the good one (pawns on the other colour), black's the bad one")
        },
        ("lygia" to 11) to { b -> onlyKinds(b, "kp", "p") ?: v(b.pawns(true).any { p -> (p.first == 0 || p.first == 7) && b.pawns(false).none { abs(it.first - p.first) <= 2 } }, "an outside passed rook pawn") },
        ("lygia" to 12) to { b -> v(b.pieces.none { it.third.lowercaseChar() in "qrb" } && b.count(true, 'n') == 1 && b.count(false, 'n') == 0 && b.pawns(true).isNotEmpty() && b.pawns(false).size >= 2, "a knight against pawns") },
    )

    private fun shortGames(t: TutorLessons) = t.lessons.filter { it.kind is LessonFormat.ShortGame }

    private fun checkTutor(id: String) {
        val trail = TutorLessons.all.first { it.tutorId == id }
        val wrong = ArrayList<String>()
        for (l in shortGames(trail)) {
            val fen = (l.kind as LessonFormat.ShortGame).startFen
            val g = ChessGame.fromFen(fen)
            if (fen.split(' ')[1] != "w") wrong += "${l.number} '${l.name}': the student plays white"
            if (g.inCheck() || g.legalMoves().isEmpty()) wrong += "${l.number} '${l.name}': not playable ($fen)"
            val rule = rules[id to l.number] ?: run { wrong += "${l.number} '${l.name}': no theme rule"; null }
            rule?.invoke(B(fen))?.let { wrong += "${l.number} '${l.name}': $it ($fen)" }
        }
        // what the tutor says when each game opens speaks of the title
        val writer = BasicCoachWriter()
        val persona = CoachPersonas.byId(id)
        for (l in trail.lessons.filter { it.kind !is LessonFormat.Puzzles }) {
            val said = runBlocking { writer.write(l.startSpec(), WriterContext("", persona)) }.orEmpty()
            if (!said.contains(l.name, ignoreCase = true)) wrong += "${l.number}: opening comment '$said' does not speak of '${l.name}'"
        }
        // full games that are openings: the app has the opening in its training catalogue
        val catalogue = File("../composeApp/src/commonMain/composeResources/files/training/openings").list().orEmpty().toSet()
        for ((title, files) in openings.filter { it.key.first == id }) {
            if (files.none { prefix -> catalogue.any { it.startsWith(prefix) } }) wrong += "'${title.second}': no opening in the catalogue (${files})"
        }
        assertTrue(wrong.isEmpty(), "$id:\n" + wrong.joinToString("\n"))
    }

    /** (tutor, title) -> catalogue file prefixes of the opening the title names. Repertoire and strategy titles name no single opening. */
    private val openings: Map<Pair<String, String>, List<String>> = mapOf(
        ("raffi" to "Abertura Italiana") to listOf("italiana"),
        ("vitor" to "Defesa Siciliana") to listOf("siciliana"), ("vitor" to "Abertura Inglesa") to listOf("inglesa"),
        ("kamila" to "Defesa Índia do Rei") to listOf("india-rei"), ("kamila" to "Gambito da Dama com ataque de minoria") to listOf("gambito-dama"),
        ("carol" to "Abertura Escocesa") to listOf("escocesa"), ("carol" to "Defesa Escandinava") to listOf("escandinava"), ("carol" to "Defesa Philidor") to listOf("philidor"),
        ("roberto" to "Defesa Francesa") to listOf("francesa"), ("roberto" to "Defesa Caro-Kann") to listOf("caro-kann"),
        ("lygia" to "Gambito da Dama Recusado") to listOf("gambito-dama-recusado"), ("lygia" to "Ruy Lopez (Espanhola)") to listOf("espanhola"),
        ("thiele" to "Estrutura Benoni e Índia do Rei") to listOf("benoni", "india-rei"),
    )

    @Test fun `AC-AUL-38 sarah`() {
        checkTutor("sarah")
        // Sarah's own lines and the hint under each game title
        val lines = LessonLines.parse(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText())
        val strings = File("../composeApp/src/commonMain/composeResources/values/strings.xml").readText()
        fun hint(n: Int) = Regex("""<string name="lesson_sarah_stop_$n">([^<]*)</string>""").find(strings)!!.groupValues[1]
        val keywords = mapOf(9 to listOf("valor", "troca"), 10 to listOf("roque", "role"), 11 to listOf("afog"), 12 to listOf("mate", "dama"),
            13 to listOf("centro"), 14 to listOf("soltas", "sem defesa"), 15 to listOf("mate"))
        val wrong = ArrayList<String>()
        for ((n, words) in keywords) {
            val line = lines.lines(n, LessonMoment.OPEN).joinToString(" ")
            val hint = hint(n)
            if (words.none { line.contains(it, true) }) wrong += "$n: opening line '$line' does not speak of $words"
            if (words.none { hint.contains(it, true) }) wrong += "$n: hint '$hint' does not speak of $words"
        }
        assertTrue(!hint(14).contains("de propósito") && !hint(15).contains("muita vantagem"), "the hints of 14 and 15 promise what the game does not do")
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    @Test fun `AC-AUL-38 raffi`() = checkTutor("raffi")
    @Test fun `AC-AUL-38 carol`() = checkTutor("carol")
    @Test fun `AC-AUL-38 roberto`() = checkTutor("roberto")
    @Test fun `AC-AUL-38 lygia`() = checkTutor("lygia")
    @Test fun `AC-AUL-38 vitor`() = checkTutor("vitor")
    @Test fun `AC-AUL-38 kamila`() = checkTutor("kamila")
    @Test fun `AC-AUL-38 laura`() = checkTutor("laura")
    @Test fun `AC-AUL-38 thiele`() = checkTutor("thiele")
    @Test fun `AC-AUL-38 igor`() = checkTutor("igor")
    @Test fun `AC-AUL-38 raphael`() = checkTutor("raphael")
    @Test fun `AC-AUL-38 fabiano`() = checkTutor("fabiano")

    @Test fun everyTutorHasARuleForEveryShortGame() {
        for (t in TutorLessons.all.filter { it.lessons.isNotEmpty() }) assertEquals(4, shortGames(t).size, t.tutorId)
    }
}

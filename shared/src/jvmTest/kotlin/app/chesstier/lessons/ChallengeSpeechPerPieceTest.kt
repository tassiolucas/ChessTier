package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-AUL-44 (#956): in the "Primeiros passos" challenges Sarah has her own lines for each piece (rook, bishop, queen,
 * knight, king, pawn) in four moments (open, hint, done, miss), two variants for done and miss, and no sentence is
 * shared between pieces. Tássio, 19/12/2026, on "Desafio do bispo": "Essa parte é sempre repetitiva porque ela repete
 * as mesmas frases para peças diferentes".
 */
class ChallengeSpeechPerPieceTest {
    private val strings: Map<String, String> = Regex("""<string name="([^"]+)">([^<]*)</string>""")
        .findAll(File("../composeApp/src/commonMain/composeResources/values/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    private val pieces = mapOf("rook" to "torre", "bishop" to "bispo", "queen" to "dama", "knight" to "cavalo", "king" to "rei", "pawn" to "peão")
    private val moments = mapOf("open" to listOf(""), "hint" to listOf(""), "done" to listOf("_1", "_2"), "miss" to listOf("_1", "_2"))

    private fun keys(piece: String) = moments.flatMap { (m, v) -> v.map { "fs_challenge_speech_${m}_$piece$it" } }

    @Test fun ac_aul_44_every_piece_has_lines_for_open_hint_done_and_miss() {
        val missing = pieces.keys.flatMap { p -> keys(p).filter { it !in strings } }
        assertTrue(missing.isEmpty(), "missing: $missing")
    }

    @Test fun ac_aul_44_the_old_one_line_for_all_pieces_is_gone() {
        val old = strings.keys.filter { it.matches(Regex("fs_challenge_speech_(rook|bishop|queen|knight|king|pawn)|fs_challenge_(hint|done)_speech")) }
        assertEquals(emptyList(), old)
    }

    @Test fun ac_aul_44_no_sentence_is_shared_between_pieces_even_after_swapping_the_piece_name() {
        val names = Regex("""\b(a |o |as |os )?(torre|bispo|dama|cavalo|rei|peão)s?\b""", RegexOption.IGNORE_CASE)
        val seen = HashMap<String, Pair<String, String>>() // shape of the sentence -> (piece, key)
        val clashes = pieces.keys.flatMap { p ->
            keys(p).filter { it in strings }.flatMap { k ->
                strings.getValue(k).split(Regex("(?<=[.!?])\\s+")).mapNotNull { sentence ->
                    val shape = names.replace(sentence, "X").lowercase()
                    val first = seen.getOrPut(shape) { p to k }
                    if (first.first != p) "$k repeats the shape of ${first.second}: $sentence" else null
                }
            }
        }
        assertTrue(clashes.isEmpty(), clashes.joinToString("\n"))
    }

    @Test fun ac_aul_44_each_piece_opens_by_name_and_variants_differ() {
        for ((p, pt) in pieces) {
            assertTrue(strings.getValue("fs_challenge_speech_open_$p").contains(pt, ignoreCase = true), "$p opening does not name the piece")
            assertTrue(strings.getValue("fs_challenge_speech_done_${p}_1") != strings.getValue("fs_challenge_speech_done_${p}_2"), "$p done variants equal")
            assertTrue(strings.getValue("fs_challenge_speech_miss_${p}_1") != strings.getValue("fs_challenge_speech_miss_${p}_2"), "$p miss variants equal")
        }
    }
}

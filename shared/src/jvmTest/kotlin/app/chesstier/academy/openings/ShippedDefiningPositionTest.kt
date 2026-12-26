package app.chesstier.academy.openings

import app.chesstier.data.GameRecord
import app.chesstier.openings.book.BookFile
import app.chesstier.openings.book.OpeningBookTree
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val root = File("../composeApp/src/commonMain/composeResources/files")

/**
 * AC-ACA-27, with the book, the catalog and the opening packs that ship: a game cut right after the position that DEFINES an opening (the move
 * after which its name is settled, as a player of it would say) counts for that pack, whatever comes after it, for every pack. A pack that
 * enters without a defining position here, or without a rule or a declared exception, fails the test.
 */
class ShippedDefiningPositionTest {
    private val tree = OpeningBookTree.build(checkNotNull(BookFile.parse(File(root, "openings/book.txt").readText()))).tree
    private val packs = File(root, "training/openings").listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
        .map { checkNotNull(TrainingPackReader.parse(it.readText())) }
    private val all = packs.associateBy { it.id }

    /** Plies of the main line after which the opening is settled (1.b3 = 1; 1.e4 c5 2.c3 = 3). */
    private val defining = mapOf(
        "alekhine" to 2, "ataque-indio-rei" to 3, "benoni-moderna" to 6, "bird" to 1, "bogo-india" to 6, "budapeste" to 4, "caro-kann" to 2,
        "catala" to 5, "colle" to 7, "dois-cavalos" to 6, "escandinava" to 2, "escocesa" to 5, "eslava" to 4, "espanhola" to 5, "francesa" to 2,
        "gambito-benko" to 6, "gambito-dama-aceito" to 4, "gambito-dama-recusado" to 4, "gambito-danes" to 5, "gambito-evans" to 7,
        "gambito-rei" to 3, "grunfeld" to 6, "holandesa" to 2, "india-dama" to 6, "india-rei" to 6, "inglesa" to 1, "italiana" to 5, "larsen" to 1,
        "london" to 5, "moderna" to 2, "nimzo-india" to 6, "nimzo-india-rubinstein" to 7, "petrov" to 4, "philidor" to 4, "pirc" to 4,
        "ponziani" to 5, "quatro-cavalos" to 6, "reti" to 3, "semi-eslava" to 8, "siciliana-alapin" to 3, "siciliana-dragao" to 10,
        "siciliana-najdorf" to 10, "siciliana-rossolimo" to 5, "siciliana-scheveningen" to 10, "siciliana-sveshnikov" to 10, "smith-morra" to 5,
        "trompowsky" to 3, "vienense" to 3,
    )

    /** Packs whose game cut at the defining position counts for another pack, and why. Empty when every pack counts for itself. */
    private val exceptions = emptyMap<String, Pair<Set<String>, String>>()

    private fun pgn(p: TrainingPack, plies: Int) =
        p.lines.first().moves.map { it.san }.take(plies).withIndex().joinToString(" ") { (i, s) -> if (i % 2 == 0) "${i / 2 + 1}. $s" else s }

    private var n = 0
    private fun playedAs(pgn: String, color: String): Set<String> {
        val games = OpeningHistory.read(List(3) { GameRecord(id = "d${n++}", result = if (color == "white") "1-0" else "0-1", pgn = pgn, userColor = color, mode = "free") }, tree)
        return OpeningHistory.played(games, all).map { it.pack.id }.toSet()
    }

    @Test fun `AC-ACA-27 every pack has a defining position, so a new pack must be declared here`() {
        assertEquals(packs.map { it.id }.toSet(), defining.keys, "packs without a defining position (or defining positions of packs that are gone)")
        defining.forEach { (id, plies) -> assertTrue(plies in 1..all.getValue(id).lines.first().moves.size, "$id: $plies plies is not inside its main line") }
    }

    @Test fun `AC-ACA-27 a game cut right after the defining position counts for its pack`() {
        val wrong = packs.mapNotNull { p ->
            val got = playedAs(pgn(p, defining.getValue(p.id)), if (p.side == PackSide.WHITE) "white" else "black")
            val expected = exceptions[p.id]?.first ?: setOf(p.id)
            if (got == expected) null else "${p.id} (cut at ${defining.getValue(p.id)}): counted $got, expected $expected"
        }
        assertEquals(emptyList(), wrong)
    }

    @Test fun `AC-ACA-27 every declared exception is still needed and says why`() {
        exceptions.forEach { (id, e) ->
            assertTrue(e.second.isNotBlank(), "$id: an exception needs its reason")
            val p = all.getValue(id)
            assertTrue(playedAs(pgn(p, defining.getValue(id)), if (p.side == PackSide.WHITE) "white" else "black") != setOf(id), "$id no longer needs its exception")
        }
    }

    @Test fun `AC-ACA-27 a specific name never counts for a general or sibling pack`() {
        // The Nimzo-Indian before and after its Rubinstein system: each counts for its own pack only.
        assertEquals(setOf("nimzo-india"), playedAs("1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. Qc2 O-O", "black"))
        assertEquals(setOf("nimzo-india-rubinstein"), playedAs("1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. e3 O-O", "black"))
        // The Sicilian before its Dragon, Najdorf and Scheveningen is the generic one; the open Sicilian is not the Rossolimo or the Alapin.
        assertEquals(emptySet(), playedAs("1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3", "black"))
        assertEquals(emptySet(), playedAs("1. e4 c5 2. Nf3 Nc6 3. d4", "white"))
        assertEquals(emptySet(), playedAs("1. e4 c5 2. Nf3", "white"))
        // The Benoni is not the Modern Benoni until ...e6, and the Benko is its own gambit.
        assertEquals(emptySet(), playedAs("1. d4 Nf6 2. c4 c5 3. d5 d6", "black"))
        assertEquals(setOf("gambito-benko"), playedAs("1. d4 Nf6 2. c4 c5 3. d5 b5", "black"))
    }

    @Test fun `AC-ACA-27 general openings do not count for any pack`() {
        val general = mapOf(
            "a generic Sicilian" to "1. e4 c5",
            "a generic Sicilian, 2.Nf3 d6" to "1. e4 c5 2. Nf3 d6",
            "the open game" to "1. e4 e5 2. Nf3",
            "the open game, Black's reply" to "1. e4 e5 2. Nf3 Nc6",
            "a queen's pawn game" to "1. d4 d5",
            "an Indian game" to "1. d4 Nf6 2. c4",
            "a King's pawn game" to "1. e4",
            "a queen's pawn game, 2.Nf3" to "1. d4 d5 2. Nf3",
        )
        for ((what, pgn) in general) for (color in listOf("white", "black")) {
            assertEquals(emptySet(), playedAs(pgn, color), "$what as $color")
        }
    }
}

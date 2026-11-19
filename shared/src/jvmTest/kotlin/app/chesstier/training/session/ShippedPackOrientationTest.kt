package app.chesstier.training.session

import app.chesstier.academy.openings.FichaBookReader
import app.chesstier.academy.openings.FichaSide
import app.chesstier.chess.ChessGame
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val root = File("../composeApp/src/commonMain/composeResources/files")
private fun packs(track: String): List<TrainingPack> =
    File(root, "training/$track").listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }
        .map { assertNotNull(TrainingPackReader.parse(it.readText()), it.name) }

/** The training board faces the side of the pack, for every shipped pack (#486). */
class ShippedPackOrientationTest {
    @Test fun everyShippedPackIsTrainedFromItsOwnSide() {
        val all = listOf("openings", "middlegame", "endgames").associateWith(::packs)
        assertEquals(listOf(48, 11, 10), all.values.map { it.size })
        all.values.flatten().forEach { p ->
            val flow = TrainingFlow(p, assertNotNull(TrainingSession.of(p), p.id))
            assertEquals(p.side == PackSide.WHITE, flow.studentWhite, p.id)
        }
    }

    @Test fun theOpeningFichasAndTheirPacksAgreeOnTheSide() {
        val book = assertNotNull(FichaBookReader.parse(File(root, "academy/openings/fichas.json").readText()))
        val bySide = packs("openings").associate { it.id to it.side }
        book.fichas.forEach { f ->
            val side = bySide[f.id] ?: return@forEach
            assertEquals(f.side == FichaSide.WHITE, side == PackSide.WHITE, f.id)
        }
        assertTrue(book.fichas.any { it.id in bySide })
    }

    @Test fun aBlackPackStartsOnTheStartPositionAndTheWhiteMoveComesInAnimated() {
        packs("openings").filter { it.side == PackSide.BLACK }.forEach { p ->
            val flow = TrainingFlow(p, assertNotNull(TrainingSession.of(p), p.id))
            val start = p.lines.first().startFen ?: ChessGame.STARTING_FEN
            assertEquals(start, assertIs<TrainingView.Intro>(flow.view()).fen, p.id)
            flow.start()
            val s = assertIs<TrainingView.Settling>(flow.view(), p.id).settle
            assertEquals(start, s.frames.first().fen, p.id)
            assertNotNull(s.frames.last().moved, p.id)
        }
    }
}

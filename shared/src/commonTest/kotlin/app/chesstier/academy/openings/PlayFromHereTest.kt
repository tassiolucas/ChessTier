package app.chesstier.academy.openings

import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.engine.EngineKind
import app.chesstier.journey.CommonBoardSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PlayFromHereTest {
    private val ficha = Ficha("t", "C50", "Italiana", FichaSide.WHITE, 1, 2, "e4 e5 Nf3 Nc6 Bc4 Bc5", "w", listOf("p"), listOf("p"), "s")

    @Test fun fenAfterAllMovesIsTheEndOfTheMainLine() {
        val fen = assertNotNull(PlayFromHere.fen(ficha, plies = 6))
        assertEquals("r1bqk1nr/pppp1ppp/2n5/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4", fen)
    }

    @Test fun fenAtAnEarlierPlyStopsThere() =
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq e6 0 2", PlayFromHere.fen(ficha, plies = 2))

    @Test fun plyOutOfRangeHasNoPosition() {
        assertNull(PlayFromHere.fen(ficha, plies = 7))
        assertNull(PlayFromHere.fen(ficha, plies = -1))
    }

    @Test fun freeMatchSetupCarriesTheStartPosition() {
        val fen = PlayFromHere.fen(ficha, plies = 6)
        val setup = FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.entries.first(), startFen = fen)
        assertEquals(fen, setup.startFen)
    }
}

package app.chesster

import app.chesster.engine.EngineKind
import app.chesster.engine.STOCKFISH_ELO_MIN
import app.chesster.engine.botMatchSettings
import app.chesster.engine.maiaBinFor
import app.chesster.engine.opponentFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OpponentCatalogTest {
    @Test
    fun lowEloUsesStockfishSkill() {
        val spec = opponentFor(400)
        assertEquals(EngineKind.STOCKFISH, spec.kind)
        assertEquals(true, spec.caption.contains("skill"))
    }

    @Test
    fun midEloUsesExactMaiaHundred() {
        assertEquals(1500, maiaBinFor(1500))
        assertEquals(1500, maiaBinFor(1540))
        assertEquals(EngineKind.HUMAN_MAIA, opponentFor(1500).kind)
        assertEquals(1500, opponentFor(1500).maiaBin)
    }

    @Test
    fun highEloUsesStockfish() {
        val spec = opponentFor(2400)
        assertEquals(EngineKind.STOCKFISH, spec.kind)
        assertEquals(2400, spec.elo)
    }

    @Test
    fun botSetupUsesMaiaBinAndLimitsStockfishElo() {
        val maia = botMatchSettings(EngineKind.HUMAN_MAIA, 1500, 12)
        assertEquals(EngineKind.HUMAN_MAIA, maia.kind)
        assertEquals(1500, maia.maiaRatingBin)
        assertNull(maia.depth)

        val low = botMatchSettings(EngineKind.STOCKFISH, 1100, 8)
        assertEquals(EngineKind.STOCKFISH, low.kind)
        assertEquals(STOCKFISH_ELO_MIN, low.elo)
        assertEquals(8, low.depth)

        val mid = botMatchSettings(EngineKind.STOCKFISH, 1600, 20)
        assertEquals(1600, mid.elo)
        assertEquals(20, mid.depth)
    }
}

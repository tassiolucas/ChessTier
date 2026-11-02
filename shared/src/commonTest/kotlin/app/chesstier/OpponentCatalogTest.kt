package app.chesstier

import app.chesstier.engine.EngineKind
import app.chesstier.engine.maiaBinFor
import app.chesstier.engine.opponentFor
import kotlin.test.Test
import kotlin.test.assertEquals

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
}

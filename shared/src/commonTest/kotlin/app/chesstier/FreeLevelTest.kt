package app.chesstier

import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeLevel
import app.chesstier.game.levelFreeElo
import kotlin.test.Test
import kotlin.test.assertEquals

class FreeLevelTest {
    @Test fun botFollowsThePlayersEloWithAnEasierAndHarderOption() {
        assertEquals(300, levelFreeElo(EngineKind.STOCKFISH, 300, FreeLevel.SAME))
        assertEquals(200, levelFreeElo(EngineKind.STOCKFISH, 300, FreeLevel.EASIER))
        assertEquals(400, levelFreeElo(EngineKind.STOCKFISH, 300, FreeLevel.HARDER))
    }

    @Test fun neverOutsideWhatTheEngineCanPlay() {
        assertEquals(0, levelFreeElo(EngineKind.STOCKFISH, 50, FreeLevel.EASIER))
        assertEquals(1100, levelFreeElo(EngineKind.HUMAN_MAIA, 0, FreeLevel.SAME))
    }
}

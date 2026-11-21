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

    /** #545: "No meu nível" is the profile's Elo, ±100 for the other two, for any profile. */
    @Test fun levelsFollowTheProfileEloOfEveryPlayer() {
        for ((rating, same) in listOf(0 to 0, 600 to 600, 1500 to 1500)) {
            assertEquals(same, levelFreeElo(EngineKind.STOCKFISH, rating, FreeLevel.SAME))
            assertEquals((same - 100).coerceAtLeast(0), levelFreeElo(EngineKind.STOCKFISH, rating, FreeLevel.EASIER))
            assertEquals(same + 100, levelFreeElo(EngineKind.STOCKFISH, rating, FreeLevel.HARDER))
        }
        assertEquals(1500, levelFreeElo(EngineKind.HUMAN_MAIA, 1500, FreeLevel.SAME))
    }
}

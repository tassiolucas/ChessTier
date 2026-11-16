package app.chesstier.ui.academy.endgames

import androidx.compose.runtime.staticCompositionLocalOf
import app.chesstier.academy.AcademyStore
import app.chesstier.academy.endgames.EndgamesArea
import app.chesstier.assets.AssetStore
import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.PackedTablebaseOracle
import app.chesstier.endgame.syzygy.openSyzygyPack
import app.chesstier.endgame.defaultEndgameOracle
import app.chesstier.endgame.NoEndgameOracle
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.FallbackHumanEngine
import app.chesstier.engine.NativeChessEngine

/** What the Finais screens need from the app: progress, "continue" memory, the engine and the tablebase judge. */
class EndgamesEnvironment(
    val area: EndgamesArea,
    val academyStore: AcademyStore?,
    val newEngine: () -> ChessEngine,
    val oracle: EndgameOracle,
    /** Starts the tablebase pack download when entering Finais; nothing to do without a pack. */
    val prepare: suspend () -> Unit = {},
) {
    companion object {
        /** Production: native engine for the opponent, downloaded Syzygy pack (3-4 pieces) else Lichess (cached) for judging. */
        fun default(area: EndgamesArea, academyStore: AcademyStore, assets: AssetStore): EndgamesEnvironment {
            val oracle = PackedTablebaseOracle(assets, ::openSyzygyPack, defaultEndgameOracle())
            return EndgamesEnvironment(area, academyStore, { NativeChessEngine() }, oracle, oracle::prepare)
        }

        /** Isolated screen (no app wiring): in-memory progress, heuristic engine, no tablebase. */
        fun isolated(): EndgamesEnvironment =
            EndgamesEnvironment(EndgamesArea(InMemoryKeyValueStore()), null, { FallbackHumanEngine() }, NoEndgameOracle)
    }
}

/** Provided by App; without it the screens run isolated (previews, screenshot tests). */
val LocalEndgamesEnvironment = staticCompositionLocalOf<EndgamesEnvironment?> { null }

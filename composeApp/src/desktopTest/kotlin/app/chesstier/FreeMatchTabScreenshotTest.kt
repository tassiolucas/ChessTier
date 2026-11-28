package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.TimeControl
import app.chesstier.journey.CommonBoardSet
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** AC-JOG-07: a partida livre com relógio aparece na aba, com a barra inferior (print em build/screenshots). */
class FreeMatchTabScreenshotTest {
    @Test fun `AC-JOG-07 partida livre na aba com barra inferior`() {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        runBlocking {
            facade.initialize()
            facade.beginFreeMatch(FreeMatchSetup(EngineKind.STOCKFISH, 1200, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, TimeControl(60_000)))
            facade.startMarkedGame(null)
        }
        val stack = BackStack(Destination.FreePlay).push(Destination.FreeSetup).showFreeMatchOnTab()
        val file = File("build/screenshots/ac-jog-07-partida-livre-com-barra.png")
        renderApp(facade, stack, file)
        assertTrue(file.length() > 0)
    }
}

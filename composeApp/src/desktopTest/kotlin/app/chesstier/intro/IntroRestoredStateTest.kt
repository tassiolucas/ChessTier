package app.chesstier.intro

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.renderApp
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals

/** A restored Intro naming an unknown opponent falls back to where the user came from instead of a blank screen. */
class IntroRestoredStateTest {
    private val out = File("build/screenshots/intro-restored").apply { mkdirs() }

    private fun facade() = TrainingFacade(random = Random(1), board = MockChessnutBoard())

    @Test
    fun unknownOpponentPopsBackToTheScreenBelow() {
        val invalid = File(out, "invalid.png")
        val home = File(out, "home.png")
        renderApp(facade(), BackStack().push(Destination.Intro("nobody")), invalid)
        renderApp(facade(), BackStack(), home)
        assertContentEquals(home.readBytes(), invalid.readBytes())
    }
}

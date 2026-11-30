package app.chesstier.academy.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.chess.ChessGame
import app.chesstier.training.pack.TrainingCards
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.CardExit
import app.chesstier.training.session.PileLayers
import app.chesstier.training.session.PileSlot
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** #489: pile layers by count, the card's flip, and the card leaving the table. Prints go to build/screenshots/training-motion. */
class TrainingCardMotionScreenshotTest {
    private val out = File("build/screenshots/training-motion").apply { mkdirs() }
    private val pack = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/italiana.json").readText())!!
    private val answers = TrainingCards.of(pack).associate { it.fen to it.answerSan }
    private val ctx = TrainingContext("Italiana", "", true, null, null, null, null)
    private val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})
    private val noBoard = BoardInteraction({ false }, { emptySet() }, { _, _ -> })

    private fun TrainingFlow.rest() { while (settling != null) settled() }
    private fun TrainingFlow.answer() {
        val m = checkNotNull(ChessGame.fromFen(fen).parseMove(answers.getValue(fen))); play(m.from, m.to)
    }
    private fun onPile(): TrainingFlow {
        val f = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack))).also { it.start() }
        repeat(3) { while (f.view() !is TrainingView.Card && f.stage.name != "DONE") { f.answer(); f.rest() } ; if (f.view() is TrainingView.Card) return f }
        return f
    }

    private fun shoot(name: String, reduce: Boolean = false, atMs: Long = 1000, content: @androidx.compose.runtime.Composable () -> Unit) {
        listOf(false, true).forEach { night ->
            val scene = ImageComposeScene(390 * 2, 844 * 2, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) { PaperBackground { CompositionLocalProvider(LocalReduceMotion provides reduce) { content() } } }
            }
            scene.render(0)
            (1..4).forEach { scene.render(atMs * 1_000_000L * it / 5) } // the animations need a few frames to run
            val image = scene.render(atMs * 1_000_000L)
            val bytes = checkNotNull(image.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            File(out, "$name-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
        }
    }

    private fun piles(counts: Triple<Int, Int, Int>) = mapOf(PileSlot.IN_PILE to counts.first, PileSlot.COMING_BACK to counts.second, PileSlot.IN_HEAD to counts.third)

    private fun pilesScreen(counts: Triple<Int, Int, Int>, behind: Int) = @androidx.compose.runtime.Composable {
        Column(Modifier_pad, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Counters(piles(counts))
            HardCard(androidx.compose.ui.Modifier.fillMaxWidth(), layers = animatedLayers(layersBehind(behind))) { Text("Carta da vez · $behind atrás") }
        }
    }

    // ---- state: layers by count ----
    @Test fun layersFollowTheCountsOfThePiles() {
        assertEquals(listOf(4, 0, 0), listOf(5, 0, 0).map(PileLayers::of))
        assertEquals(listOf(2, 1, 2), listOf(2, 1, 2).map(PileLayers::of))
        assertEquals(listOf(0, 0, 4), listOf(0, 0, 5).map(PileLayers::of))
    }

    @Test fun theMainPileDrawsTheCardOnTheTablePlusTheOnesBehind() {
        assertEquals(listOf(0, 1, 2, 3, 3, 3), listOf(0, 1, 2, 3, 4, 20).map(::layersBehind))
    }

    @Test fun pileStateStartsAllInThePileAndTheMainPileHasTheRestBehind() {
        val f = onPile()
        val v = assertIs<TrainingView.Card>(f.view())
        assertEquals(v.counts.getValue(PileSlot.IN_PILE) - 1, v.behind)
        assertEquals(0, v.counts.getValue(PileSlot.IN_HEAD))
    }

    @Test fun theBackIsNotInTheFrontAndShowsAfterHelp() {
        val f = onPile()
        assertNull(assertIs<TrainingView.Card>(f.view()).back)
        f.askForHelp()
        assertNotNull(assertIs<TrainingView.Card>(f.view()).back)
    }

    // ---- screenshots ----
    @Test fun piles_5_0_0() = shoot("pilhas-5-0-0", content = pilesScreen(Triple(5, 0, 0), 4))
    @Test fun piles_2_1_2() = shoot("pilhas-2-1-2", content = pilesScreen(Triple(2, 1, 2), 1))
    @Test fun piles_0_0_5() = shoot("pilhas-0-0-5", content = pilesScreen(Triple(0, 0, 5), 0))

    @Test fun cardBack_afterFlip() {
        val f = onPile(); f.askForHelp()
        shoot("verso") { TrainingScreen(f.view(), ctx, noBoard, actions) }
    }

    @Test fun cardBack_midFlipAndReducedMotion() {
        val f = onPile(); f.askForHelp()
        shoot("verso-meio-do-flip", atMs = 120) { TrainingScreen(f.view(), ctx, noBoard, actions) } // no crash mid-turn
        shoot("verso-reduzir-movimento", reduce = true, atMs = 400) { TrainingScreen(f.view(), ctx, noBoard, actions) }
    }

    @Test fun solvedCard_flyingOut() {
        val f = onPile(); f.answer()
        val s = assertIs<TrainingView.Settling>(f.view())
        assertEquals(CardExit.SOLVED, s.settle.exit)
        val frame = s.settle.frames.last()
        shoot("carta-resolvida") { Column(Modifier_pad) { CardLeaving(s, frame.fen, frame.moved, true, CardExit.SOLVED, 0f) } }
        assertEquals(2, s.upcoming.size)
        shoot("carta-saindo") { Column(Modifier_pad) { CardLeaving(s, frame.fen, frame.moved, true, CardExit.SOLVED, 0.5f) } }
    }

    @Test fun stackedCards_midTransition() { // #520: the next card is under it with its own board
        val f = onPile(); f.answer()
        val s = assertIs<TrainingView.Settling>(f.view())
        val frame = s.settle.frames.last()
        shoot("monte-empilhado-meio") { Column(Modifier_pad) { CardLeaving(s, frame.fen, frame.moved, true, CardExit.SOLVED, 0.4f) } }
        shoot("monte-empilhado-reduzir", reduce = true) { Column(Modifier_pad) { CardLeaving(s, frame.fen, frame.moved, true, CardExit.SOLVED, 0.5f) } }
    }

    @Test fun missedCard_slidesToTheBottom() {
        val f = onPile(); f.askForHelp(); f.answer()
        val s = assertIs<TrainingView.Settling>(f.view())
        assertEquals(CardExit.SENT_BACK, s.settle.exit)
        val frame = s.settle.frames.last()
        listOf("0" to 0f, "descendo" to 0.35f, "por-tras" to 0.75f).forEach { (n, p) ->
            shoot("carta-errada-volta-$n") { Column(Modifier_pad) { CardLeaving(s, frame.fen, frame.moved, true, CardExit.SENT_BACK, p) } }
        }
    }
}

private val Modifier_pad = androidx.compose.ui.Modifier.padding(16.dp)

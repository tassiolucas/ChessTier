package app.chesstier.ui.academy.tactics

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.puzzle.LessonPosition
import app.chesstier.resources.Res
import app.chesstier.resources.academy_tactics_play_give_up
import app.chesstier.resources.academy_tactics_play_hint
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalBoardProbe
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.boardRect
import androidx.compose.runtime.CompositionLocalProvider
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * #619: prints of the tactics board in the four states (start, hint 1 = the piece, hint 2 = the arrow, solution shown), day and night,
 * 360x640 at font 1x and 1.3x, and in landscape (640x360). Prints go to `docs/design/619-taticas/`. The test fails when the board
 * leaves the screen or "Dica" / "Ver a solução" are not on screen at the start.
 */
@OptIn(ExperimentalTestApi::class)
class TacticsPlayScreenshotTest {
    private val out = File("../docs/design/619-taticas").apply { mkdirs() }
    private val fen = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private val pool = listOf(LessonPosition("a", fen, listOf("a1a8"), 1500, setOf("backRankMate")), LessonPosition("b", fen, listOf("a1a8"), 1600, setOf("backRankMate")))

    private fun shoot(wDp: Int, hDp: Int, font: Float, night: Boolean): List<String> {
        val density = 1.5f
        val problems = mutableListOf<String>()
        val hint = runBlocking { getString(Res.string.academy_tactics_play_hint) }
        val giveUp = runBlocking { getString(Res.string.academy_tactics_play_give_up) }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also { runBlocking { it.initialize() } }
        val boards = mutableListOf<Rect>()
        runSkikoComposeUiTest(size = Size(wDp * density, hDp * density), density = Density(density, font)) {
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalBoardProbe provides { boards += it.boardRect() }) {
                    ChessTierTheme(night = night) { PaperBackground { TacticsPlayContent(facade, "cycle", pool, onBack = {}) } }
                }
            }
            fun settle(ms: Int = 2_000) = repeat(ms / 250) { mainClock.advanceTimeBy(250) }
            val tag = "${wDp}x$hDp-fonte${if (font == 1f) "1x" else "1,3x"}-${if (night) "noite" else "dia"}"
            fun print(state: String) {
                val image = Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap())
                File(out, "$state-$tag.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("PNG vazio")).bytes)
            }
            settle()
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            val board = boards.last()
            if (board.bottom > root.bottom + 1f || board.right > root.right + 1f) problems += "$tag: tabuleiro passa da tela $board em $root"
            if (wDp > hDp && board.height < root.height * 0.75f) problems += "$tag: tabuleiro não usa a altura em paisagem"
            for (label in listOf(hint, giveUp)) {
                val nodes = onAllNodesWithText(label).fetchSemanticsNodes()
                if (nodes.isEmpty()) problems += "$tag: \"$label\" não está na tela"
            }
            print("1-inicio")
            onNodeWithText(hint).performClick(); settle(); print("2-dica-peca")
            onNodeWithText(hint).performClick(); settle(); print("3-dica-seta")
            onNodeWithText(giveUp).performClick(); settle(3_000); print("4-solucao")
        }
        return problems
    }

    @Test fun printsAndLayoutOfThePlayScreen() {
        val problems = buildList {
            for (night in listOf(false, true)) for (font in listOf(1f, 1.3f)) {
                addAll(shoot(360, 640, font, night))
                addAll(shoot(640, 360, font, night))
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }
}

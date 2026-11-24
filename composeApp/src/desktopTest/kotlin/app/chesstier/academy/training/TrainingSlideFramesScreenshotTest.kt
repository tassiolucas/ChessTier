package app.chesstier.academy.training

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import app.chesstier.chess.ChessGame
import app.chesstier.training.session.SettleTiming
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * #589, the proof the emulator cannot give (it cannot capture a 260 ms animation): the board's slide, filmed on the Compose
 * test clock (`mainClock.autoAdvance = false`) at 0, 65, 130, 195 and 260 ms after the slide starts. No real time is involved,
 * so the frames are the same on every run. Sheets and frames go to build/screenshots/589-deslize (copied to docs/design/589-deslize).
 */
@OptIn(ExperimentalTestApi::class)
class TrainingSlideFramesScreenshotTest : TrainingMotionRig() {
    private val out = File("build/screenshots/589-deslize").apply { mkdirs() }
    private val marks = listOf(0L, 65L, 130L, 195L, 260L)

    private fun androidx.compose.ui.test.ComposeUiTest.board(): BufferedImage = onAllNodesWithTag(TRAINING_BOARD_TAG).onFirst().captureToImage() /* the card's pile: the first board is the one in front */.toAwtImage()

    /**
     * Waits (in frames of the test clock) until [match] slides start, then takes the board at each of [marks]. [start] is what the
     * student does; nothing else moves the clock but this function.
     */
    private fun androidx.compose.ui.test.ComposeUiTest.film(rig: Rig, name: String, match: (Glide) -> Boolean, start: () -> Unit = {}): List<BufferedImage> {
        rig.glides.clear()
        start()
        var guard = 0
        while (rig.glides.none(match) && guard++ < 400) mainClock.advanceTimeBy(16)
        assertTrue(rig.glides.any(match), "$name: the slide never started: ${rig.glides}")
        val frames = mutableListOf<BufferedImage>()
        var now = 0L
        marks.forEach { t ->
            mainClock.advanceTimeBy(t - now, ignoreFrameDuration = true)
            now = t
            frames += board()
        }
        save(name, frames)
        return frames
    }

    private fun save(name: String, frames: List<BufferedImage>) {
        val w = frames.first().width
        val h = frames.first().height
        val head = 26
        val sheet = BufferedImage(w * frames.size + 8 * (frames.size - 1), h + head, BufferedImage.TYPE_INT_RGB)
        val g = sheet.createGraphics()
        g.color = Color.WHITE; g.fillRect(0, 0, sheet.width, sheet.height)
        frames.forEachIndexed { i, f ->
            g.color = Color.BLACK
            g.drawString("$name  t = ${marks[i]} ms", i * (w + 8) + 4, 17)
            g.drawImage(f, i * (w + 8), head, null)
            ImageIO.write(f, "png", File(out, "$name-t${marks[i].toString().padStart(3, '0')}ms.png"))
        }
        g.dispose()
        ImageIO.write(sheet, "png", File(out, "$name.png"))
    }

    private fun same(a: BufferedImage, b: BufferedImage) = (0 until a.height).all { y -> (0 until a.width).all { x -> a.getRGB(x, y) == b.getRGB(x, y) } }

    /** A real slide: the piece is somewhere new at every mark until it lands, so the frames are pairwise different up to 195 ms. */
    private fun assertGlides(name: String, f: List<BufferedImage>) {
        for (i in 0 until 4) for (j in i + 1 until 4) assertTrue(!same(f[i], f[j]), "$name: frames ${marks[i]} and ${marks[j]} ms are identical, the piece did not move between them")
        assertTrue(!same(f[0], f[4]), "$name: the piece is where it started at 260 ms")
    }

    private fun androidx.compose.ui.test.ComposeUiTest.playByTouch(rig: Rig, from: String, to: String) =
        trainingInteraction(rig.flow) { it(); rig.ticks() }.onMove(from, to)

    @Test fun filmsThePlayersSlideOnEveryScreenAndTheOpponentsForComparison() = runRig { rig ->
        val flow = rig.flow
        val done = mutableSetOf<String>()
        var wrongOnce = false
        var guard = 0
        while (flow.stage.name != "DONE" && guard++ < 300) {
            settle(flow)
            if (flow.stage.name == "DONE" || flow.settling != null) continue
            val (from, to) = rig.lineMove()
            val before = ChessGame.fromFen(flow.fen)
            val piece = checkNotNull(before.pieceAt(from))
            val screen = flow.view()::class.simpleName.orEmpty()
            if (!wrongOnce && flow.stage.name == "ALONE") { // a miss in phase 2 sends the position back: "Jogar de novo" slides it home, and it opens "Os difíceis" later
                wrongOnce = true
                val wrong = before.legalMoves().first { it.from != from || it.to != to }
                val wrongPiece = checkNotNull(before.pieceAt(wrong.from))
                tapMove(rig, wrong.from, wrong.to)
                val back = film(rig, "05-jogar-de-novo-volta", { it.from == wrong.to && it.to == wrong.from && it.piece == wrongPiece })
                assertGlides("05-jogar-de-novo-volta", back)
                continue
            }
            val first = screen to flow.stage.name
            val name = when {
                screen == "Run" && flow.stage.name == "GUIDED" && "01" !in done -> "01-fase1-lance-do-jogador".also { done += "01" }
                screen == "Hardest" && "03" !in done -> "03-os-dificeis-lance-do-jogador".also { done += "03" }
                screen == "Card" && "04" !in done -> "04-flash-card-lance-do-jogador".also { done += "04" }
                else -> null
            }
            if (name == null) { tapMove(rig, from, to); continue }
            val frames = film(rig, name, { it.from == from && it.to == to && it.piece == piece }) { playByTouch(rig, from, to) }
            assertGlides(name, frames)
            if (name.startsWith("01")) { // the opponent's answer on the same screen, the reference the student's move must match
                val reply = film(rig, "02-fase1-lance-do-adversario", { it.piece.isUpperCase() != piece.isUpperCase() })
                assertGlides("02-fase1-lance-do-adversario", reply)
            }
            assertNotNull(first)
        }
        assertEquals(setOf("01", "03", "04"), done, "every screen must have been filmed")
        assertTrue(out.listFiles().orEmpty().any { it.name.startsWith("05-") }, "the \"Jogar de novo\" return was not filmed")
    }

    /** The bug the QA found: a wrong move let go by hand must stay put. Only the mistake's arrows animate in the frames; the probe proves no slide started. */
    @Test fun filmsAWrongMoveLetGoByHandStayingWhereItFell() = runRig { rig ->
        toPhaseTwo(rig)
        val (from, to) = rig.lineMove()
        val wrong = ChessGame.fromFen(rig.flow.fen).legalMoves().first { it.from != from || it.to != to }
        rig.glides.clear()
        dragPiece(wrong.from, wrong.to)
        assertNotNull(rig.flow.mistakeOrNull())
        val frames = mutableListOf<BufferedImage>()
        var now = 0L
        marks.forEach { t -> mainClock.advanceTimeBy(t - now, ignoreFrameDuration = true); now = t; frames += board() }
        save("06-arrasto-errado-sem-deslize", frames)
        assertEquals(emptyList(), rig.glides)
        assertTrue(SettleTiming.AUTO_RETRY_MS > marks.last())
    }
}

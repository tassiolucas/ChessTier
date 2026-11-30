package app.chesstier.academy.training

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.training.pack.TrainingCards
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingHeading
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

/** #456 training screens 6h–6n against the approved boards, day and night. Prints go to build/screenshots/training. */
class TrainingScreensScreenshotTest {
    private val out = File("build/screenshots/training").apply { mkdirs() }
    private val pack: TrainingPack = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/italiana.json").readText())!!
    private val line: List<Pair<String, String>> = run {
        val g = ChessGame.fromFen(ChessGame.STARTING_FEN)
        pack.lines.first().moves.mapNotNull { m ->
            val mv = checkNotNull(g.parseMove(m.san)); g.applyMove(mv)
            (mv.from to mv.to).takeIf { m.why != null }
        }
    }

    private companion object { const val ARROW_SETTLE_NS = 1_000_000_000L }

    private fun flow() = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
    private fun TrainingFlow.rest() { while (settling != null) settled() }
    private fun TrainingFlow.play(range: IntRange) = range.forEach { play(line[it].first, line[it].second); rest() }
    private fun TrainingFlow.guided() = also { start(); play(line.indices) }

    private val ctx = TrainingContext(
        "Italiana", TrainingHeading.moves("e4 e5 Nf3 Nc6 Bc4 Bc5"), true, TrainingHeading.levels(1, 3), eloBefore = 612, eloAfter = 624, reviewDays = 1,
    )
    private val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})

    private fun shoot(name: String, flow: TrainingFlow, ctx: TrainingContext = this.ctx) {
        listOf(false, true).forEach { night ->
            val scene = ImageComposeScene(390 * 2, 844 * 2, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) {
                    PaperBackground {
                        TrainingScreen(flow.view(), ctx, BoardInteraction({ false }, { emptySet() }, { _, _ -> }), actions)
                    }
                }
            }
            scene.render(0)
            scene.render(ARROW_SETTLE_NS / 4) // arrows animate for 450 ms: advance the clock past it before the print
            val image = scene.render(ARROW_SETTLE_NS)
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close(); scene.close()
            assertTrue(bytes.isNotEmpty())
            val tag = "$name-${if (night) "noite" else "dia"}"
            File(out, "$tag.png").writeBytes(bytes)
            sideBySide(tag, bytes)
        }
    }

    /** Approved board (left) next to this render (right), for the PR; skipped where the boards are not on disk. */
    private fun sideBySide(tag: String, mine: ByteArray) {
        val board = File(System.getProperty("training.boards") ?: "/work/briefs/assets/telas-treino", "$tag.png").takeIf { it.exists() } ?: return
        val left = Image.makeFromEncoded(board.readBytes()); val right = Image.makeFromEncoded(mine)
        val h = 844 * 2; val lw = left.width * h / left.height; val rw = right.width * h / right.height
        val surface = Surface.makeRasterN32Premul(lw + rw + 20, h)
        surface.canvas.clear(0xFF888888.toInt())
        surface.canvas.drawImageRect(left, Rect.makeXYWH(0f, 0f, lw.toFloat(), h.toFloat()))
        surface.canvas.drawImageRect(right, Rect.makeXYWH(lw + 20f, 0f, rw.toFloat(), h.toFloat()))
        File(out, "$tag-lado-a-lado.png").writeBytes(checkNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)).bytes)
    }

    @Test fun h_intro() { shoot("6h", flow()) }
    @Test fun i_guided() { shoot("6i", flow().also { it.start(); it.play(0..1) }) }
    @Test fun j_aloneWithMistake() {
        val f = flow().guided(); f.play(0..1)
        f.play("f3", "g5") // Ng5 instead of Bc4
        assertIs<TrainingView.Run>(f.view()); shoot("6j", f)
    }
    @Test fun k_hardest() {
        val f = flow().guided(); f.play(0..0); f.askForHelp(); f.play(1..line.lastIndex)
        assertIs<TrainingView.Hardest>(f.view()); shoot("6k", f)
    }
    private fun toPile(): TrainingFlow {
        val f = flow().guided(); f.play(line.indices); f.play(line.indices)
        assertIs<TrainingView.Card>(f.view()); return f
    }
    @Test fun l_cardFront() { shoot("6l", toPile()) }
    @Test fun m_cardBack() { val f = toPile(); f.askForHelp(); shoot("6m", f) }
    @Test fun n_done() {
        val f = toPile()
        var guard = 0
        val answers = TrainingCards.of(pack).associate { it.fen to it.answerSan }
        while (f.view() is TrainingView.Card && guard++ < 60) {
            val move = ChessGame.fromFen(f.fen).let { g -> g.parseMove(answers.getValue(f.fen))!! }
            f.play(move.from, move.to); f.rest()
        }
        val done = assertIs<TrainingView.Done>(f.view())
        assertEquals(line.size, done.moves)
        shoot("6n", f)
    }

    // ---- Meio de jogo e finais (6o–6r): same engine, a theme pack ----
    private fun fixture(id: String) = TrainingPackReader.parse(File("src/desktopTest/resources/training-fixtures/$id.json").readText())!!

    private fun themeFlow(p: TrainingPack) = TrainingFlow(p, checkNotNull(TrainingSession.of(p)))
    private fun themeCtx(p: TrainingPack, group: String?, levels: String) = TrainingContext(
        p.title, TrainingHeading.subtitle(p), true, levels, eloBefore = 612, eloAfter = 624, reviewDays = 1, kind = p.phase, groupLabel = group,
    )
    private fun firstLine(p: TrainingPack): List<Pair<String, String>> {
        val l = p.lines.first(); val g = ChessGame.fromFen(l.startFen ?: ChessGame.STARTING_FEN)
        return l.moves.mapNotNull { m -> val mv = checkNotNull(g.parseMove(m.san)); g.applyMove(mv); (mv.from to mv.to).takeIf { m.why != null } }
    }

    @Test fun o_middlegameIntro() {
        val p = fixture("coluna-aberta-torre"); val f = themeFlow(p)
        assertEquals(p.phase, f.phase); shoot("6o", f, themeCtx(p, null, TrainingHeading.levels(1, 2)))
    }
    @Test fun p_middlegameGuided() {
        val p = fixture("coluna-aberta-torre"); val f = themeFlow(p)
        f.start(); assertIs<TrainingView.Run>(f.view()); shoot("6p", f, themeCtx(p, null, TrainingHeading.levels(1, 2)))
    }
    @Test fun q_endgameIntro() {
        val p = fixture("regra-do-quadrado"); val f = themeFlow(p)
        shoot("6q", f, themeCtx(p, "Finais de peões", TrainingHeading.levels(1, 1)))
    }
    @Test fun r_endgameGuided() {
        val p = fixture("regra-do-quadrado"); val f = themeFlow(p)
        f.start(); assertIs<TrainingView.Run>(f.view()); shoot("6r", f, themeCtx(p, "Finais de peões", TrainingHeading.levels(1, 1)))
    }
    @Test fun themeFixturesCanBeTrainedAndRunToTheEnd() {
        listOf("coluna-aberta-torre", "regra-do-quadrado").forEach { id ->
            val p = fixture(id); val f = themeFlow(p); f.start()
            firstLine(p).forEach { (from, to) -> f.play(from, to); while (f.settling != null) f.settled() }
            assertIs<TrainingView.Run>(f.view())
        }
    }
}

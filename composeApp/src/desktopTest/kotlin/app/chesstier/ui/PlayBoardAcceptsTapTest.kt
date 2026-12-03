package app.chesstier.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.DespachoNaThreadDoRender
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.game.PlayerColor
import app.chesstier.sim.OponenteRoteirizado
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap

/**
 * #559: renders the real [PlayScreen] (360×640 dp) and touches the board (tap the piece, tap the target).
 * After every tutor line the next move must go in. Anything the screen puts between the tutor and the board
 * that makes [boardInput] return null (the old "ask the threat" state) makes this test fail.
 * Plain UI test (no *ScreenshotTest name, not in `sim`): runs in the PR's compose-unit.
 */
class PlayBoardAcceptsTapTest {
    private val w = 720
    private val h = 1280

    private var frame = 0L

    // AC-REL-09: sem isto, o `delay` do selo/animação acorda o Compose na DefaultExecutor em paralelo com o `render` desta thread
    // (BroadcastFrameClock x FlushCoroutineDispatcher, deadlock). Os despertares só rodam em [renderiza], na thread do teste.
    private val despacho = DespachoNaThreadDoRender()
    private fun ImageComposeScene.renderiza() = run { despacho.drenar(); render(frame) }

    private fun ImageComposeScene.pump(ms: Int = 30) {
        Thread.sleep(ms.toLong())
        frame += ms * 1_000_000L
        renderiza().close()
    }

    private fun ImageComposeScene.until(what: String, state: () -> String, timeoutMs: Int = 15_000, cond: () -> Boolean) {
        var waited = 0
        while (!cond()) {
            if (waited >= timeoutMs) fail("timeout waiting for: $what; ${state()}")
            pump(); waited += 30
        }
    }

    /** Board rectangle in px: the frame is the only pair of long dark horizontal lines under the header (no test tags needed). */
    private fun ImageComposeScene.boardTopAndCell(): Pair<Int, Float> {
        frame += 30_000_000L
        val image = renderiza()
        val bmp = Bitmap.makeFromImage(image)
        image.close()
        fun dark(c: Int) = ((c shr 16 and 255) + (c shr 8 and 255) + (c and 255)) / 3 < 90
        val rows = (300 until h).filter { y -> (20 until w - 20).count { x -> dark(bmp.getColor(x, y)) } > (w - 40) * 0.9 }
        if (rows.size < 2) fail("board frame not found on screen")
        // The cell comes from the frame's width, not from the last dark row: with the 128 dp bust the move bar's border is on screen too (#647).
        val top = rows.first()
        val xs = (0 until w).filter { x -> dark(bmp.getColor(x, top)) }
        return top to (xs.last() - xs.first() + 1) / 8f
    }

    private fun ImageComposeScene.tap(x: Float, y: Float) {
        val at = Offset(x, y)
        sendPointerEvent(PointerEventType.Move, at)
        sendPointerEvent(PointerEventType.Press, at)
        pump(); sendPointerEvent(PointerEventType.Release, at)
        pump()
    }

    private fun ImageComposeScene.tapSquare(board: Pair<Int, Float>, sq: String) {
        val (top, c) = board
        tap(w / 2f + (sq[0] - 'a' - 3.5f) * c, top + (8 - sq[1].digitToInt() + 0.5f) * c)
    }

    @Test
    fun touchOnAPieceIsAcceptedAfterEveryTutorLine() {
        // 1.a4 b5 2.Ra3 b4 (the tutor warns about the threat on a3: a pawn for a rook is above the 300 cp cutoff) 3.h3 a6 4.g3 a5
        val facade = TrainingFacade(
            random = Random(1),
            board = MockChessnutBoard(),
            engine = OponenteRoteirizado(listOf("b7b5", "b5b4", "a7a6", "a6a5")),
            sessions = SessionRepository(InMemoryKeyValueStore()),
        )
        runBlocking { facade.initialize(); facade.setTeachMode(TeachMode.NEVER); facade.startGame(PlayerColor.WHITE) }
        val scene = ImageComposeScene(w, h, Density(2f), coroutineContext = despacho) {
            ChessTierTheme { PaperBackground { PlayScreen(facade, {}, false, {}, {}) } }
        }
        try {
            repeat(10) { scene.pump() }
            val top = scene.boardTopAndCell()
            fun dump() = "board=$top moves=${facade.moves.value} feed=${facade.coachFeed.value.size} teaching=${facade.teaching.value != null} active=${facade.gameActive.value} screen=${facade.screenMode.value}"
            for ((i, move) in listOf("a2a4", "a1a3", "h2h3", "g2g3").withIndex()) {
                val before = facade.moves.value.size
                scene.until("tutor line / board ready before move ${i + 1}", ::dump) { facade.moves.value.size == before }
                scene.tapSquare(top, move.substring(0, 2))
                scene.tapSquare(top, move.substring(2, 4))
                scene.until("move ${i + 1} ($move) accepted by the board and the opponent replied", ::dump) { facade.moves.value.size == before + 2 }
                // The tutor does not speak after every move: give a line time to land, then touch again.
                repeat(40) { scene.pump() }
            }
            assertTrue(facade.coachFeed.value.any { "Cuidado" in it }, "the threat alert was one of the tutor lines: ${facade.coachFeed.value}")
        } finally { scene.close() }
    }
}

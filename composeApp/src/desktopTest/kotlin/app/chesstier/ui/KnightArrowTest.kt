package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.chess.BoardOrientation
import app.chesstier.game.PlayerColor
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Knight arrows draw the approved "L" (#456, board 6j); the print goes to build/screenshots/training/knight-arrow-*.png. */
class KnightArrowTest {
    private val cell = 40f
    private fun at(file: Int, rank: Int) = Offset(file * cell + cell / 2, (7 - rank) * cell + cell / 2)

    @Test fun knightMovesGetAnLWithTheLongLegFirst() {
        val f3 = at(5, 2); val g5 = at(6, 4)
        assertTrue(isKnightMove(f3, g5, cell))
        assertEquals(listOf(f3, Offset(f3.x, g5.y), g5), arrowPath(f3, g5, cell)) // up two, right one
        val b1 = at(1, 0); val c3 = at(2, 2)
        assertEquals(listOf(b1, Offset(b1.x, c3.y), c3), arrowPath(b1, c3, cell))
        val g1 = at(6, 0); val e2 = at(4, 1) // two sideways, one up: horizontal leg first
        assertEquals(listOf(g1, Offset(e2.x, g1.y), e2), arrowPath(g1, e2, cell))
    }

    @Test fun otherMovesStayStraight() {
        listOf(at(3, 1) to at(3, 3), at(0, 0) to at(7, 7), at(2, 2) to at(3, 3), at(0, 0) to at(1, 3)).forEach { (a, b) ->
            assertFalse(isKnightMove(a, b, cell)); assertEquals(listOf(a, b), arrowPath(a, b, cell))
        }
    }

    @Test fun screenshot() {
        val arrows = listOf(
            BoardArrow("d2", "d4", ArrowStyle.LINE_RIGHT), BoardArrow("f3", "g5", ArrowStyle.LINE_WRONG),
            BoardArrow("b1", "c3", ArrowStyle.LINE_RIGHT), BoardArrow("g1", "e2", ArrowStyle.LINE_WRONG),
        )
        val out = File("build/screenshots/training").apply { mkdirs() }
        listOf(false, true).forEach { night ->
            val scene = ImageComposeScene(390 * 2, 390 * 2, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
                ChessTierTheme(night = night) {
                    PaperBackground {
                        Box(Modifier.fillMaxSize().padding(16.dp)) {
                            ChessBoardView(
                                placement = "rnbqkbnr/pppppppp/8/8/8/5N2/PPPPPPPP/RNBQKBNR", userColor = PlayerColor.WHITE,
                                orientation = BoardOrientation.Normal, highlight = null, arrows = arrows, modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
            scene.render(0); scene.render(250_000_000L)
            val image = scene.render(1_000_000_000L)
            val bytes = checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes
            image.close(); scene.close()
            File(out, "knight-arrow-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
            assertTrue(bytes.isNotEmpty())
        }
    }
}

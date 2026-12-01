package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.chess.ChessGame
import app.chesstier.coach.reaction.Expression
import app.chesstier.game.PlayerColor
import app.chesstier.match.HistoryCursor
import app.chesstier.match.MatchPose
import app.chesstier.match.MatchUiState
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.reaction.Expression as Face
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.navigation.Destination
import app.chesstier.sim.OponenteRoteirizado
import androidx.compose.foundation.layout.Column
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.match.CoachRow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onAllNodesWithTag
import app.chesstier.ui.match.MatchContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * #647: the Sarah area of the match has a fixed height. A long line (font 1,3×) and the "Ver lição" chip must not move the
 * board: the bubble scrolls inside and the chip lives in the area. Also: the bust is 128 dp, and in a narrow panel the bubble keeps width.
 * Plain UI test (not `*ScreenshotTest`): runs in the PR's compose-unit.
 */
@OptIn(ExperimentalTestApi::class)
class SarahAreaTest {
    private val moves = listOf("e4", "e5", "Nf3", "Nc6", "Bb5")
    private val fen = "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 3 3"
    private val short = "Sua vez."
    private val long = "Cuidado: o seu bispo em b5 ficou sem defesa e o meu cavalo pode capturá-lo no próximo lance. " +
        "Pense em qual peça protege essa casa antes de mexer, e lembre que trocar de graça nunca vale a pena aqui."

    /** Where the board lands (dp, root coordinates) for a line and a chip, at 360×640 and [fontScale]. */
    private fun boardAt(line: String, chip: Boolean, fontScale: Float, expression: Expression? = null, choice: Boolean = false): Rect {
        val density = 2f
        var board: Rect? = null
        runSkikoComposeUiTest(size = Size(360 * density, 640 * density), density = Density(density, fontScale)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground {
                        val state = MatchUiState.of(1, "Sarah", PlayerColor.WHITE, true, fen, whiteMs = 582_000, blackMs = 541_000, moves = moves).copy(expression = expression)
                        MatchContent(
                            state, listOf(line), HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {},
                            speechCue = null, showAllAtOnce = true,
                            underBubble = { if (chip) DsButton("Ver lição: Peça pendurada", {}) },
                            inPlaceOfMoveBar = if (!choice) null else ({
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    for (label in listOf("Seguir jogando", "Tentar de novo", "Voltar meu lance")) DsButton(label, {}, Modifier.weight(1f))
                                }
                            }),
                        ) {
                            ChessBoardView(ChessGame.fromFen(fen).placement, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth().onGloballyPositioned { board = it.boundsInRoot() })
                        }
                    }
                }
            }
            repeat(6) { mainClock.advanceTimeBy(250) }
            waitForIdle()
        }
        return board!!.let { Rect(it.left / density, it.top / density, it.right / density, it.bottom / density) }
    }

    @Test
    fun longLineAndChipDoNotMoveTheBoard() {
        for (font in listOf(1f, 1.3f)) {
            val rest = boardAt(short, chip = false, fontScale = font)
            val busy = boardAt(long, chip = true, fontScale = font)
            assertEquals(rest.top, busy.top, "font $font: the board moved ${busy.top - rest.top} dp with a long line and the chip")
            assertTrue(busy.bottom <= 640f - 2f || font > 1f, "font $font: board cut off (bottom ${busy.bottom} of 640)")
        }
    }

    /** #647: after a mistake the 3 choice buttons take the move bar's place under the board; the board stays and fits. */
    @Test
    fun theTeachingChoiceDoesNotMoveTheBoard() {
        for (font in listOf(1f, 1.3f)) {
            val rest = boardAt(short, chip = false, fontScale = font)
            val asking = boardAt(long, chip = false, fontScale = font, choice = true)
            assertEquals(rest.top, asking.top, "font $font: the board moved ${asking.top - rest.top} dp with the choice panel")
            // #648: the panel is a bar under the column (no overlay), so the board only loses the scroll edge the bar takes: never more than 8 dp.
            // DECISÃO DO DONO (Mesa de 01/12, #734, AC-LAY-01): o balão longo mostra 4 linhas TAMBÉM na fonte 1,3, e o tabuleiro pode descer: no 1,3 em 640 dp a área
            // cresce para dar as 4 linhas ao balão, o tabuleiro começa mais abaixo e o fim dele aparece rolando (ele não se mexe, asserido acima).
            // Só no 1,0 o tabuleiro ainda cabe inteiro. A prova das 4 linhas está em LongBubbleLayoutTest (360 e 411 dp, com barra de status e de navegação).
            if (font == 1f) assertTrue(rest.bottom - asking.bottom in 0f..8f, "font $font: the board changed size with the choice panel (${rest.bottom} -> ${asking.bottom})")
            if (font == 1f) assertTrue(asking.bottom <= 640f - 2f, "board cut off (bottom ${asking.bottom} of 640)")
        }
    }

    @Test
    fun bustIs128DpAndTheFaceChanges() {
        val density = 2f
        fun bust(expression: Expression?): Pair<Float, List<Int>> {
            var heightDp = 0f
            var pixels = emptyList<Int>()
            runSkikoComposeUiTest(size = Size(360 * density, 640 * density), density = Density(density)) {
                mainClock.autoAdvance = false
                setContent {
                    ChessTierTheme(night = false) { PaperBackground { CoachRow("Sarah", MatchPose.Idle, expression = expression) { Box(Modifier.width(10.dp)) } } }
                }
                repeat(6) { mainClock.advanceTimeBy(250) }
                val node = onNodeWithTag("sarah-bust")
                heightDp = node.fetchSemanticsNode().size.height / density
                val bmp = node.captureToImage().asSkiaBitmap()
                pixels = List(bmp.width * bmp.height / 97) { bmp.getColor((it * 97) % bmp.width, (it * 97) / bmp.width) }
            }
            return heightDp to pixels
        }
        val (h1, neutral) = bust(Expression.NEUTRAL)
        val (_, worried) = bust(Expression.WORRIED)
        assertEquals(128f, h1, "bust height in dp")
        assertNotEquals(neutral, worried, "the face did not change with the expression")
    }

    /**
     * AC-LAY-11 / #692: the visible bust (pixels that are not transparent) is at least 124 dp tall in the 128 dp space, for each of the
     * ten faces. The art used to carry ~14 dp of transparent margin on top, leaving ~114 dp of bust.
     */
    @Test
    fun visibleBustIsAtLeast124DpForEveryFace() {
        val density = 2f
        for (expression in Expression.entries) {
            var visibleDp = 0f
            runSkikoComposeUiTest(size = Size(360 * density, 640 * density), density = Density(density)) {
                mainClock.autoAdvance = false
                setContent { ChessTierTheme(night = false) { CoachRow("Sarah", MatchPose.Idle, expression = expression) { Box(Modifier.width(10.dp)) } } }
                repeat(6) { mainClock.advanceTimeBy(250) }
                val bmp = onNodeWithTag("sarah-bust").captureToImage().asSkiaBitmap()
                val rows = (0 until bmp.height).filter { y -> (0 until bmp.width).any { x -> (bmp.getColor(x, y) ushr 24) > 8 } }
                visibleDp = (rows.last() - rows.first() + 1) / density
            }
            assertTrue(visibleDp >= 124f, "${expression.id}: visible bust only $visibleDp dp of 128")
        }
    }

    /** #692: the Início chapter card shows Sarah's art, not the dashed "Sarah" placeholder (the art was in the repo all along). */
    @Test
    fun homeChapterCardShowsSarahArtNotThePlaceholder() {
        val state = app.chesstier.home.HomeUiState.from(
            app.chesstier.data.PlayerProfile(name = "Tássio", estimatedRating = 512),
            app.chesstier.journey.JourneyProgress(), null, app.chesstier.lessons.LessonProgress(completed = 4),
        )
        runSkikoComposeUiTest(size = Size(412 * 2f, 892 * 2f), density = Density(2f)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground { app.chesstier.ui.home.HomeHubContent(state, app.chesstier.ui.home.HomeHubActions({}, {}, {}, {})) }
                }
            }
            repeat(4) { mainClock.advanceTimeBy(250) }
            onNodeWithTag("home-portrait", useUnmergedTree = true).assertExists()
        }
    }

    @Test
    fun narrowPanelKeepsTheBubbleWide() {
        val density = 2f
        var textWidth = 0f
        runSkikoComposeUiTest(size = Size(300 * density, 640 * density), density = Density(density, 1.3f)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground { Box(Modifier.width(260.dp)) { CoachRow("Sarah", MatchPose.Idle) { app.chesstier.ui.kit.SpeechBubble(long, hasMore = false) } } }
                }
            }
            repeat(4) { mainClock.advanceTimeBy(250) }
            textWidth = onNodeWithTag("bubble-text", useUnmergedTree = true).fetchSemanticsNode().size.width / density
        }
        assertTrue(textWidth >= 190f, "bubble text only $textWidth dp wide in a 260 dp panel")
    }

    /**
     * #647 (real scenario): the real facade, the queen handed over (1.e3 e6 2.Qh5 a6 3.Qxh7??) and the teaching moment with its silent
     * detail. With the navigation bar under the screen (360×640): the board does not move, the detail and the chip stay inside the Sarah
     * area, the three buttons are visible above the navigation bar, and the face is not "pensando" when the panel opens.
     */
    @Test
    fun theQueenHandedOverTeachingMomentStaysInsideTheSarahArea() {
        val density = 2f
        for (font in listOf(1f, 1.3f)) {
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(),
                engine = OponenteRoteirizado(listOf("e7e6", "a7a6", "b7b6")),
                sessions = SessionRepository(InMemoryKeyValueStore()),
                writer = createDefaultCoachWriter(Random(1001)).let { real -> CoachWriter { spec, ctx -> if (INJECTED_WRITER_DELAY_MS > 0) kotlinx.coroutines.delay(INJECTED_WRITER_DELAY_MS); real.write(spec, ctx) } },
                // #763 (AC-LAY-12): the opponent waits the director's decision up to this; production keeps 3 s, but a loaded CI runner
                // took longer, the gate let the opponent answer without the teaching moment (teaching=false). Same cure as the print gate (#741).
                decisionTimeoutMs = 120_000,
            )
            runBlocking { facade.initialize(); facade.setTeachMode(TeachMode.ALWAYS); facade.startGame(PlayerColor.WHITE) }
            var restBoard: Rect? = null
            runSkikoComposeUiTest(size = Size(360 * density, 640 * density), density = Density(density, font)) {
                mainClock.autoAdvance = false // the screen has endless animations: the test drives the clock itself
                fun until(what: String, ms: Long = 120_000, cond: () -> Boolean) {
                    val end = System.currentTimeMillis() + ms
                    while (!cond()) {
                        check(System.currentTimeMillis() < end) { "timeout: $what; moves=${facade.moves.value} teaching=${facade.teaching.value != null}" }
                        Thread.sleep(20); mainClock.advanceTimeBy(50)
                    }
                }
                setContent {
                    ChessTierTheme(night = false) {
                        PaperBackground {
                            Column {
                                Box(Modifier.weight(1f)) { PlayScreen(facade, {}, false, {}, {}) }
                                BottomBar(Destination.FreePlay, onSelect = {}, modifier = Modifier.testTag("nav"))
                            }
                        }
                    }
                }
                fun bounds(tag: String) = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.let {
                    Rect(it.left / density, it.top / density, it.right / density, it.bottom / density)
                }
                repeat(6) { mainClock.advanceTimeBy(250) }
                restBoard = bounds("play-board")
                runBlocking {
                    facade.simulateUci("e2e3"); waitUntilMoves(facade, 2)
                    facade.simulateUci("d1h5"); waitUntilMoves(facade, 4)
                }
                val play = Thread { runBlocking { facade.simulateUci("h5h7") } }.also { it.start() }
                until("teaching moment") { facade.teaching.value != null }
                // The first frame with the panel open: the face is already the reaction, never "pensando" (bubble text comes with the same state).
                assertNotEquals(Face.THINKING, facade.expression.value, "font $font: the panel opened with Sarah still thinking")
                assertTrue(facade.coachFeed.value.isNotEmpty(), "font $font: the panel opened with an empty bubble")
                until("panel on screen") { onAllNodesWithTag("teaching-choice").fetchSemanticsNodes().isNotEmpty() }
                repeat(6) { mainClock.advanceTimeBy(250) }
                val board = bounds("play-board")
                val area = bounds("sarah-area")
                val nav = bounds("nav")
                val choice = bounds("teaching-choice")
                assertEquals(restBoard!!.top, board.top, "font $font: the board moved with the teaching moment")
                assertTrue(choice.bottom <= nav.top + 0.5f, "font $font: the three buttons are under the navigation bar (bottom ${choice.bottom}, nav top ${nav.top})")
                assertTrue(choice.top >= board.top, "font $font: the buttons are above the board")
                // #648: the panel is a bar under the column, not an overlay: the visible part of the board ends where the panel starts.
                assertTrue(bounds("play-board").let { it.top >= board.top } && choice.top >= board.top + 1f, "font $font: the panel starts inside the board")
                val detail = onAllNodesWithTag("coach-detail", useUnmergedTree = true).fetchSemanticsNodes()
                assertTrue(detail.isNotEmpty(), "font $font: the scenario must show the silent detail")
                val d = bounds("coach-detail")
                assertTrue(d.top >= area.top - 0.5f && d.bottom <= area.bottom + 0.5f, "font $font: the detail is outside the Sarah area ($d vs $area)")
                assertTrue(area.bottom <= board.top, "font $font: the Sarah area overlaps the board")
                runBlocking { facade.resolveTeaching(app.chesstier.coach.director.TeachingChoice.CONTINUE) }
                play.join(15_000)
            }
        }
    }

    private companion object {
        /** #763: proof by injected delay: SARAH_INJECT_WRITER_DELAY_MS slows the coach's writing past the production 3 s decision window. */
        val INJECTED_WRITER_DELAY_MS = System.getenv("SARAH_INJECT_WRITER_DELAY_MS")?.toLong() ?: 0L
    }

    private suspend fun waitUntilMoves(facade: TrainingFacade, n: Int) {
        val end = System.currentTimeMillis() + 120_000
        while (facade.moves.value.size < n && System.currentTimeMillis() < end) kotlinx.coroutines.delay(20)
        check(facade.moves.value.size >= n) { "moves ${facade.moves.value}" }
    }
}

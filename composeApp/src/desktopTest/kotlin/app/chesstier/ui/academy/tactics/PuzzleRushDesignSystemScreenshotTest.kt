package app.chesstier.ui.academy.tactics

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.chesstier.academy.tactics.PuzzleRush
import app.chesstier.academy.tactics.RushEnd
import app.chesstier.academy.tactics.RushRecord
import app.chesstier.academy.tactics.TacticsGroup
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.PlayerProfile
import app.chesstier.home.HomeUiState
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.LessonProgress
import app.chesstier.puzzle.LessonPosition
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import app.chesstier.ui.home.RUSH_ROW_TAG
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * AC-LAY-19 (#978): as telas da Corrida de puzzles seguem o Design System do Penpot (6h-intro, 7b-puzzle, 6n-fim, 6e-taticas e 5d-inicio),
 * sem componente nem estilo próprio. Pedido do Dono, 24/12: "Quero o que já estamos seguindo como padrão."
 */
@OptIn(ExperimentalTestApi::class)
class PuzzleRushDesignSystemScreenshotTest {
    private val fen = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private val pool = (1..8).map { LessonPosition("p$it", fen, listOf("a1a8"), 1000 + it, setOf("backRankMate")) }
    private val right = Move.fromUci("a1a8")!!
    private val wrong = Move.fromUci("a1a7")!!
    private var now = 10_000L
    private val store = InMemoryKeyValueStore()
    private val held = RushHeld()

    private var ambient: app.chesstier.ui.ChessStyle? = null

    private fun ComposeUiTest.host(best: Int = 0, onBack: () -> Unit = {}, onAgain: () -> Unit = {}) {
        if (best > 0) store.putString("puzzle_rush_best", best.toString())
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                ChessTierTheme(night = false) { AppPaper { ambient = app.chesstier.ui.LocalChessStyle.current; PuzzleRushContent(pool, RushRecord(store), { now }, held, onBack, onAgain) } }
            }
        }
        mainClock.advanceTimeBy(250)
    }

    private fun ComposeUiTest.step(ms: Long = 250) { runOnIdle { held.tick++ }; mainClock.advanceTimeBy(ms); repeat(3) { mainClock.advanceTimeByFrame() } }

    private fun ComposeUiTest.start() { onNodeWithTag(RUSH_START_TAG).performClick(); mainClock.advanceTimeBy(250) }

    private fun ComposeUiTest.play(move: Move) { runOnIdle { held.play(held.rush!!, move) }; step() }

    @Test fun `AC-LAY-19 the intro is the 6h layout - plate in the header, a card, a strip of cells and one primary without Voltar`() = runScreenTest {
        host(best = 45)
        onNodeWithText("TÁTICAS · CORRIDA").assertExists()
        onNodeWithText("Corrida de puzzles").assertExists()
        onNodeWithText("MINUTOS").assertExists()
        onNodeWithText("VIDAS").assertExists()
        onNodeWithText("RECORDE").assertExists()
        onNodeWithTag(RUSH_BEST_TAG).assertTextEquals("45")
        onNodeWithTag(RUSH_START_TAG).assertExists()
        // The arrow of the header is the way back: no second "Voltar" button on the intro.
        assertEquals(0, onAllNodesWithText("Voltar").fetchSemanticsNodes().size)
    }

    @Test fun `AC-LAY-19 without a record the strip shows a dash and no extra sentence`() = runScreenTest {
        host()
        onNodeWithTag(RUSH_BEST_TAG).assertTextEquals("—")
        assertEquals(0, onAllNodesWithText("Sem recorde ainda", ignoreCase = true).fetchSemanticsNodes().size)
    }

    @Test fun `AC-LAY-19 the game is the 7b layout - kit clock, lives in the progress squares and the mistake in a card, no hearts`() = runScreenTest {
        host(); start()
        onNodeWithText("TÁTICAS · CORRIDA").assertExists()
        onNodeWithTag(RUSH_TIME_TAG).assertTextEquals("3:00")
        assertEquals(0, onAllNodesWithText("♥").fetchSemanticsNodes().size + onAllNodesWithText("♡").fetchSemanticsNodes().size)
        play(wrong)
        // The lives are the existing segments: one filled square less, announced to the screen reader.
        onNodeWithTag(RUSH_LIVES_TAG).assertContentDescriptionEquals("2 vidas restantes")
        onNodeWithTag(RUSH_FEEDBACK_TAG).assertTextEquals("Errou! −1 vida")
        play(right)
        onNodeWithTag(RUSH_FEEDBACK_TAG).assertTextEquals("Certo! +10")
    }

    /** AC-TAB-12: the run wears the player's Clássico (default preference), through the app's own ProvidePlayerBoard; never the hatched Jornal fallback. */
    @Test fun `AC-TAB-12 the game wears the players Classico and no other board`() = runScreenTest {
        host(); start()
        val board = checkNotNull(ambient).board
        val classico = app.chesstier.journey.OpponentBoards.GENERIC.skin.day
        assertTrue(board.pattern != app.chesstier.ui.SquarePattern.Halftone, "hatched Jornal board")
        assertEquals(classico.dark.toInt(), board.dark.toArgb())
        assertEquals(classico.light.toInt(), board.light.toArgb())
        val pixels = onRoot().captureToImage().toPixelMap()
        val dark = board.dark
        val seen = (0 until pixels.height step 3).any { y -> (0 until pixels.width step 3).any { x -> pixels[x, y] == dark } }
        assertTrue(seen, "the Clássico dark square is on the printed screen")
    }

    @Test fun `AC-LAY-19 the end is the 6n layout - title in ink, points and record cards, primary and secondary`() = runScreenTest {
        host(best = 70)
        held.result = RushResult(70, 3, RushEnd.TIME, 70, newRecord = true)
        mainClock.advanceTimeBy(500)
        onNodeWithTag(RUSH_NEW_RECORD_TAG).assertTextEquals("Novo recorde!")
        onNodeWithText("PONTOS").assertExists()
        onNodeWithText("RECORDE").assertExists()
        onNodeWithTag(RUSH_FINAL_TAG).assertTextEquals("70")
        onNodeWithTag(RUSH_BEST_TAG).assertTextEquals("70")
        onNodeWithTag(RUSH_AGAIN_TAG).assertExists()
        onNodeWithText("Voltar").assertExists()
    }

    @Test fun `AC-LAY-19 the Taticas hub offers the run in the wide Ciclo card with title and line`() = runScreenTest {
        var opened = 0
        setContent {
            ChessTierTheme(night = false) {
                AppPaper { TacticsHubContent(1200, TacticsGroup.MOTIVES, "", emptyMap(), {}, {}, {}, {}, onRush = { opened++ }) }
            }
        }
        onNodeWithTag(RUSH_ENTRY_TAG).performScrollTo().performClick()
        assertEquals(1, opened)
        onNodeWithText("Corrida de puzzles").assertExists()
        onNodeWithText("3 minutos, 3 vidas, puzzles cada vez mais difíceis.").assertExists()
        assertEquals(0, onAllNodesWithText("Sem recorde ainda").fetchSemanticsNodes().size)
    }

    @Test fun `AC-LAY-19 the Inicio offers the run in the existing LinkRow`() = runScreenTest {
        var opened = 0
        val state = HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 300), JourneyProgress(), null, LessonProgress(), lessonsEntered = true)
        setContent {
            ChessTierTheme(night = false) {
                AppPaper { HomeHubContent(state, HomeHubActions({}, {}, {}, {}, onRush = { opened++ }), rushEntry = true) }
            }
        }
        onNodeWithTag(RUSH_ROW_TAG).performScrollTo().performClick()
        assertEquals(1, opened)
        onNodeWithText("Corrida de puzzles").assertExists()
        assertEquals(0, onAllNodesWithText("Sem recorde ainda").fetchSemanticsNodes().size, "the Inicio row has no record line of its own")
    }

    @Test fun `AC-TRE-37 the Inicio run row shows the saved record and nothing without one`() = runScreenTest {
        val state = HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 300), JourneyProgress(), null, LessonProgress(), lessonsEntered = true)
        val best = androidx.compose.runtime.mutableStateOf(25)
        setContent {
            ChessTierTheme(night = false) {
                AppPaper { HomeHubContent(state, HomeHubActions({}, {}, {}, {}), rushEntry = true, rushBest = best.value) }
            }
        }
        onNodeWithText("Recorde: 25 · 3 minutos, 3 vidas").performScrollTo().assertExists()
        best.value = 0
        waitForIdle()
        onNodeWithText("3 minutos, 3 vidas, puzzles cada vez mais difíceis.").assertExists()
    }

    @Test fun `AC-LAY-19 the scope files use only the design system - no own card, fixed colour, glyph icon, round corner or private clock`() {
        val root = File("src/commonMain/kotlin/app/chesstier/ui")
        assertFalse(File(root, "home/RushCard.kt").exists(), "RushCard has its own look: the Inicio uses LinkRow")
        val forbidden = listOf("Color(0x", "Color(0xFF", "RoundedCornerShape", "CircleShape", "♥", "♡", "rushClock", "Shadow(", "blur(", "colors.accent", "colors.bad", "colors.good")
        listOf("academy/tactics/PuzzleRushScreen.kt", "academy/tactics/TacticsHubScreen.kt").forEach { path ->
            val source = File(root, path).readText()
            forbidden.forEach { token ->
                // TacticsHubScreen keeps the orange "solved" line of the theme cards and of Ciclo, which are not part of this scope.
                if (path.endsWith("TacticsHubScreen.kt") && token.startsWith("colors.")) return@forEach
                assertFalse(token in source, "$path uses $token")
            }
        }
        assertTrue("GameClock(" in File(root, "academy/tactics/PuzzleRushScreen.kt").readText(), "the clock is the kit's GameClock")
    }
}

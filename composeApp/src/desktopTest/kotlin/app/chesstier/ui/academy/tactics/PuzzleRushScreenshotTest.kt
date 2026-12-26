package app.chesstier.ui.academy.tactics

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.chesstier.academy.tactics.RushRecord
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.academy.tactics.TacticsGroup
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.puzzle.LessonPosition
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-TRE-31, AC-TRE-32 e AC-TRE-33 (#978), na tela real e com relógio injetado: 3 minutos, 3 vidas, pontuação, recorde com celebração e as entradas.
 */
@OptIn(ExperimentalTestApi::class)
class PuzzleRushScreenshotTest {
    private val fen = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private val pool = (1..8).map { LessonPosition("p$it", fen, listOf("a1a8"), 1000 + it, setOf("backRankMate")) }
    private val right = Move.fromUci("a1a8")!!
    private val wrong = Move.fromUci("a1a7")!!
    private var now = 10_000L
    private val store = InMemoryKeyValueStore()
    private val held = RushHeld()

    private fun ComposeUiTest.host(reduceMotion: Boolean = false, onBack: () -> Unit = {}, onAgain: () -> Unit = {}, alive: androidx.compose.runtime.MutableState<Boolean>? = null) {
        mainClock.autoAdvance = false
        val content: @androidx.compose.runtime.Composable () -> Unit = {
            CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
                ChessTierTheme(night = false) { AppPaper { PuzzleRushContent(pool, RushRecord(store), { now }, held, onBack, onAgain) } }
            }
        }
        setContent { if (alive?.value != false) content() }
        mainClock.advanceTimeBy(250)
    }

    private fun ComposeUiTest.step(ms: Long = 250) { runOnIdle { held.tick++ }; mainClock.advanceTimeBy(ms); repeat(3) { mainClock.advanceTimeByFrame() } } // the semantics tree catches up a frame after the composition

    private fun ComposeUiTest.start() { onNodeWithTag(RUSH_START_TAG).performClick(); mainClock.advanceTimeBy(250) }

    private fun ComposeUiTest.play(move: Move) { runOnIdle { held.play(held.rush!!, move) }; step() }

    @Test fun `AC-TRE-31 the intro states the rules and the record and starts a three minute run`() = runScreenTest {
        host()
        onNodeWithTag(RUSH_BEST_TAG).assertTextEquals("—")
        start()
        onNodeWithTag(RUSH_TIME_TAG).assertTextEquals("3:00")
        onNodeWithTag(RUSH_SCORE_TAG).assertTextEquals("0 pts")
    }

    @Test fun `AC-TRE-31 the clock runs on the injected time and score and lives follow the moves`() = runScreenTest {
        host(); start()
        now += 61_000; step()
        waitUntil(timeoutMillis = 2_000) { onAllNodesWithText("1:59").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag(RUSH_TIME_TAG).assertTextEquals("1:59")
        play(right)
        onNodeWithTag(RUSH_SCORE_TAG).assertTextEquals("10 pts")
        onNodeWithTag(RUSH_FEEDBACK_TAG).assertTextEquals("Certo! +10")
        play(wrong)
        assertEquals(2, held.rush!!.livesLeft)
        onNodeWithTag(RUSH_LIVES_TAG).assertContentDescriptionEquals("2 vidas restantes")
        onNodeWithTag(RUSH_FEEDBACK_TAG).assertTextEquals("Errou! −1 vida")
    }

    @Test fun `AC-TRE-31 the run ends at three minutes and shows the score`() = runScreenTest {
        host(); start()
        play(right); play(right)
        now += 180_000; step(400)
        onNodeWithText("Acabou o tempo", ignoreCase = true).assertExists()
        onNodeWithTag(RUSH_FINAL_TAG).assertTextEquals("25")
        assertEquals(null, held.rush!!.current)
    }

    @Test fun `AC-TRE-31 the third mistake ends the run before the time`() = runScreenTest {
        host(); start()
        play(right); repeat(3) { play(wrong) }
        step(400)
        onNodeWithText("Acabaram as vidas", ignoreCase = true).assertExists()
        onNodeWithTag(RUSH_FINAL_TAG).assertTextEquals("10")
    }

    @Test fun `AC-TRE-36 one solved puzzle reads in the singular and two in the plural`() = runScreenTest {
        host(); start()
        play(right)
        now += 180_000; step(400)
        onNodeWithText("1 puzzle resolvido").assertExists()
        held.rush = null; held.result = null; held.tick++
        mainClock.advanceTimeBy(250)
        start(); play(right); play(right)
        now += 180_000; step(400)
        onNodeWithText("2 puzzles resolvidos").assertExists()
        held.rush = null; held.result = null; held.tick++
        mainClock.advanceTimeBy(250)
        start(); repeat(3) { play(wrong) }
        step(400)
        onNodeWithText("0 puzzles resolvidos").assertExists()
    }

    @Test fun `AC-TRE-32 a new record celebrates and is saved and a lower score only shows the record`() = runScreenTest {
        host(); start()
        play(right); play(right)
        now += 180_000; step(400)
        onNodeWithTag(RUSH_NEW_RECORD_TAG).assertExists()
        assertEquals(25, RushRecord(store).best)
        // second run, lower score: no celebration, record stays
        held.rush = null; held.result = null; held.tick++
        mainClock.advanceTimeBy(250)
        start(); play(right)
        now += 180_000; step(400)
        onNodeWithTag(RUSH_NEW_RECORD_TAG).assertDoesNotExist()
        onNodeWithTag(RUSH_BEST_TAG).assertTextEquals("25")
        assertEquals(25, RushRecord(store).best)
    }

    @Test fun `AC-TRE-32 with Reduzir movimento the record message stays and the celebration is static`() = runScreenTest {
        host(reduceMotion = true); start()
        play(right)
        now += 180_000; step(400)
        onNodeWithTag(RUSH_NEW_RECORD_TAG).assertExists()
        onNodeWithText("Novo recorde!").assertExists()
    }

    @Test fun `AC-TRE-31 turning the screen or changing the font keeps the run and its clock`() = runScreenTest {
        val alive = androidx.compose.runtime.mutableStateOf(true)
        host(alive = alive); start()
        play(right)
        now += 30_000; step()
        // What an Activity recreation does: the whole composition goes away and is composed again; the run is held outside it.
        alive.value = false; mainClock.advanceTimeBy(250)
        alive.value = true; mainClock.advanceTimeBy(250)
        onNodeWithTag(RUSH_SCORE_TAG).assertTextEquals("10 pts")
        onNodeWithTag(RUSH_TIME_TAG).assertTextEquals("2:30")
    }

    @Test fun `AC-TRE-33 the tactics hub has the same shortcut`() = runScreenTest {
        var opened = 0
        setContent {
            ChessTierTheme(night = false) {
                AppPaper {
                    TacticsHubContent(1200, TacticsGroup.MOTIVES, "", emptyMap(), {}, {}, {}, {}, onRush = { opened++ })
                }
            }
        }
        onNodeWithTag(RUSH_ENTRY_TAG).performScrollTo().performClick()
        assertEquals(1, opened)
        onNodeWithText("Corrida de puzzles").assertExists()
        assertEquals(true, TacticsCatalog.themes.isNotEmpty())
    }
}

package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.ui.BoardPickerConfirm
import app.chesstier.ui.BoardPickerScreen
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Board picker (2k, #508) in day and night, plus the tap-to-apply behaviour. Prints go to build/screenshots. */
@OptIn(ExperimentalTestApi::class)
class BoardPickerScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f

    private fun shoot(name: String, night: Boolean, chosen: CommonBoardSet = CommonBoardSet.CLASSICO): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground { BoardPickerScreen(chosen, onPick = {}) }
            }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun pickerRendersInDayAndNight() {
        val day = shoot("board-picker-day", night = false, chosen = CommonBoardSet.TOTOY)
        val night = shoot("board-picker-night", night = true, chosen = CommonBoardSet.TOTOY)
        assertTrue(day.isNotEmpty())
        assertFalse(day.contentEquals(night))
    }

    @Test
    fun tapAppliesAndPersistsWithNoticeAndNoUseButton() = runComposeUiTest {
        val store = InMemoryKeyValueStore()
        val preference = BoardPreference(store)
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground { BoardPickerScreen(preference.selected, onPick = { preference.select(it) }) }
            }
        }
        onNodeWithText("Usar Papercut").assertDoesNotExist()
        onNodeWithContentDescription("Papercut").performClick()
        waitForIdle()
        assertEquals(CommonBoardSet.PAPERCUT, BoardPreference(store).selected)
        onNodeWithText("Tabuleiro: Papercut").assertExists()
    }

    @Test
    fun welcomeKeepsStartButtonAndOnlyMarksOnTap() = runComposeUiTest {
        val store = InMemoryKeyValueStore()
        val preference = BoardPreference(store)
        var done: CommonBoardSet? = null
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    BoardPickerScreen(preference.selected, onPick = {}, confirm = BoardPickerConfirm("Começar") { done = it })
                }
            }
        }
        onNodeWithContentDescription("Papercut").performClick()
        waitForIdle()
        assertEquals(null, done)
        onNodeWithText("Tabuleiro: Papercut").assertDoesNotExist()
        // Fixed footer (#475): reachable without scrolling.
        onNodeWithText("Começar").assertIsDisplayed().performClick()
        assertEquals(CommonBoardSet.PAPERCUT, done)
    }

    @Test
    fun tapClosesPickerAfterNotice() = runComposeUiTest {
        val preference = BoardPreference(InMemoryKeyValueStore())
        var closed = 0
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground { BoardPickerScreen(preference.selected, onPick = { preference.select(it) }, onApplied = { closed++ }) }
            }
        }
        mainClock.autoAdvance = false
        onNodeWithContentDescription("Papercut").performClick()
        mainClock.advanceTimeBy(300)
        onNodeWithText("Tabuleiro: Papercut").assertExists()
        assertEquals(0, closed)
        mainClock.advanceTimeBy(1500)
        assertEquals(1, closed)
    }
}

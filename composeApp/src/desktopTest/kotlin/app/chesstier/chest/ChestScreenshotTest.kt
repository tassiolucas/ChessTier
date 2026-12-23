package app.chesstier.chest

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import app.chesstier.journey.JourneyProgress
import app.chesstier.runScreenTest
import app.chesstier.ui.BottomBar
import app.chesstier.ui.COLLECTIBLES_NEW_DOT_TAG
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.navigation.Destination
import app.chesstier.ui.badge.CollectiblesScreen
import app.chesstier.ui.chest.CHEST_CONTINUE_TAG
import app.chesstier.ui.chest.CHEST_NEW_TAG
import app.chesstier.ui.chest.CHEST_TAG
import app.chesstier.ui.chest.ChestOpenCelebration
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** AC-TRE-31 (#977): the chest that opens, the "novo" mark in Colecionáveis and the dot on the tab. */
@OptIn(ExperimentalTestApi::class)
class ChestScreenshotTest {
    private val out = File("build/screenshots/chest").apply { mkdirs() }
    private fun ChestOpening(trigger: ChestTrigger, item: ChestItem, dup: Boolean = false) = app.chesstier.chest.ChestOpening(trigger, item, dup, if (dup) item.rarity.duplicateXp else 0)
    private val epicPieces = ChestCatalog.of("pieces:igor")!!
    private val commonBoard = ChestCatalog.of("board:spatial")!!

    private fun androidx.compose.ui.test.ComposeUiTest.shoot(name: String) =
        File(out, "$name.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes)

    @Test fun ac_tre_31_a_new_item_shows_its_name_rarity_and_novo_and_continue_closes() = runScreenTest {
        var closed = 0
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { ChestOpenCelebration(ChestOpening(ChestTrigger.WORKOUT, epicPieces), { closed++ }) } } }
        waitForIdle()
        onNodeWithTag(CHEST_TAG, useUnmergedTree = true).assertExists()
        onNodeWithText("Peças de Igor").assertExists()
        onNodeWithText("ÉPICO").assertExists()
        onNodeWithTag(CHEST_NEW_TAG, useUnmergedTree = true).assertExists()
        onNodeWithText("Treino de hoje fechado!").assertExists()
        shoot("aberto-novo-epico")
        onNodeWithTag(CHEST_CONTINUE_TAG, useUnmergedTree = true).performClick()
        assertEquals(1, closed)
    }

    @Test fun ac_tre_31_a_repeated_item_says_it_became_xp_and_has_no_novo() = runScreenTest {
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { ChestOpenCelebration(ChestOpening(ChestTrigger.THREE_STARS, commonBoard, dup = true), {}) } } }
        waitForIdle()
        onNodeWithText("Esse você já tinha. Vira +10 XP.").assertExists()
        assertTrue(onAllNodesWithTag(CHEST_NEW_TAG, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        shoot("repetido-comum")
    }

    @Test fun ac_tre_31_with_reduced_motion_the_final_picture_is_there_at_once() = runScreenTest {
        mainClock.autoAdvance = false
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { ChestOpenCelebration(ChestOpening(ChestTrigger.EXAM, epicPieces), {}) } } }
        mainClock.advanceTimeByFrame(); waitForIdle()
        onNodeWithText("Peças de Igor").assertExists() // no clock advanced: nothing waits on an animation
    }

    @Test fun ac_tre_31_colecionaveis_marks_new_items_and_tapping_clears_the_mark() = runScreenTest {
        var seen = emptyList<String>()
        setContent {
            ChessTierTheme(night = false) {
                CollectiblesScreen(JourneyProgress(JourneyProgress.initialFloors()), chestOwned = setOf(epicPieces.id, commonBoard.id), chestFresh = setOf(epicPieces.id), onChestSeen = { seen = seen + it })
            }
        }
        waitForIdle()
        onNodeWithText("Do baú").assertExists()
        assertEquals(1, onAllNodesWithTag(CHEST_NEW_TAG, useUnmergedTree = true).fetchSemanticsNodes().size, "only the unseen item carries NOVO")
        onNodeWithText("Peças de Igor").performClick()
        assertEquals(listOf(epicPieces.id), seen)
    }

    @Test fun ac_tre_31_the_tab_shows_a_dot_only_when_there_is_something_new() = runScreenTest {
        var fresh = true
        setContent { ChessTierTheme(night = false) { BottomBar(Destination.Home, {}, collectiblesNew = fresh) } }
        waitForIdle()
        assertEquals(1, onAllNodesWithTag(COLLECTIBLES_NEW_DOT_TAG, useUnmergedTree = true).fetchSemanticsNodes().size)
        fresh = false
    }
}

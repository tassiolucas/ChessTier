package app.chesstier.chest

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.chesstier.journey.JourneyProgress
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTier
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.badge.CollectiblesScreen
import app.chesstier.ui.chest.CHEST_CONTINUE_TAG
import app.chesstier.ui.chest.CHEST_TAG
import app.chesstier.ui.chest.ChestOpenCelebration
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * AC-LAY-19 (#977): as telas novas do baú seguem o Design System do Penpot (2h-conquistado, 8b-insignia e 8a-colecionaveis),
 * sem desenho próprio, cor fixa nem popup. Pedido do Dono, 24/12: "Quero o que já estamos seguindo como padrão."
 */
@OptIn(ExperimentalTestApi::class)
class ChestDesignSystemScreenshotTest {
    private val epicPieces = ChestCatalog.of("pieces:igor")!!
    private val rareLine = ChestCatalog.of("line:raffi:1")!!
    private val commonBoard = ChestCatalog.of("board:spatial")!!
    private fun opening(item: ChestItem, trigger: ChestTrigger = ChestTrigger.WORKOUT, dup: Boolean = false) =
        ChestOpening(trigger, item, dup, if (dup) item.rarity.duplicateXp else 0)

    private fun androidx.compose.ui.test.ComposeUiTest.reward(o: ChestOpening, onContinue: () -> Unit = {}): Int {
        var background = 0
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                ChessTierTheme(night = false) { background = ChessTier.colors.background.toArgb(); ChestOpenCelebration(o, onContinue) }
            }
        }
        waitForIdle()
        return background
    }

    @Test fun `AC-LAY-19 the reward is a full screen like 2h - plate, art, title in ink, italic line, RARIDADE and ORIGEM table, one primary`() = runScreenTest {
        var closed = 0
        reward(opening(epicPieces), { closed++ })
        onNodeWithText("TREINO DE HOJE FECHADO!").assertExists()
        onNodeWithText("Peças de Igor").assertExists()
        onNodeWithText("Novo na sua coleção").assertExists()
        onNodeWithText("RARIDADE").assertExists()
        onNodeWithText("Épico").assertExists()
        onNodeWithText("ORIGEM").assertExists()
        onNodeWithText("Treino de hoje").assertExists()
        onNodeWithTag(CHEST_CONTINUE_TAG, useUnmergedTree = true).performClick()
        assertEquals(1, closed)
    }

    @Test fun `AC-LAY-19 the origin follows the trigger and a repeated item says so in the italic line`() = runScreenTest {
        reward(opening(commonBoard, ChestTrigger.EXAM, dup = true))
        onNodeWithText("Desafio do andar").assertExists()
        onNodeWithText("Esse você já tinha. Vira +10 XP.").assertExists()
        assertEquals(0, onAllNodesWithText("Novo na sua coleção").fetchSemanticsNodes().size)
    }

    @Test fun `AC-LAY-19 the reward covers the whole screen with the paper background, no dark scrim over the app`() = runScreenTest {
        val paper = reward(opening(epicPieces))
        val image = onNodeWithTag(CHEST_TAG, useUnmergedTree = true).captureToImage()
        val bitmap = image.asSkiaBitmap()
        // The side edges and the bottom corners are paper, not a scrim: a popup would leave the dimmed app there. (The top has the confetti.)
        listOf(2 to bitmap.height / 2, bitmap.width - 3 to bitmap.height / 2, 2 to bitmap.height - 2, bitmap.width - 3 to bitmap.height - 2).forEach { (x, y) ->
            assertEquals(paper, bitmap.getColor(x, y), "pixel $x,$y is not the theme background")
        }
    }

    @Test fun `AC-LAY-19 a rare line shows the tutor's line in the kit bubble`() = runScreenTest {
        reward(opening(rareLine))
        onNodeWithText("Fala rara de Raffi").assertExists()
        onNodeWithText(rareLine.text!!).assertExists()
    }

    @Test fun `AC-LAY-19 the Colecionaveis chest is a card of COLECOES - title, line and the plate N DE 26`() = runScreenTest {
        setContent { ChessTierTheme(night = false) { CollectiblesScreen(JourneyProgress(JourneyProgress.initialFloors()), chestOwned = setOf(epicPieces.id)) } }
        waitForIdle()
        onNodeWithText("COLEÇÕES").performScrollTo().assertExists()
        onNodeWithText("Do baú").performScrollTo().assertExists()
        onNodeWithText("Só para enfeitar, ganho nos treinos.").assertExists()
        onNodeWithText("1 DE ${ChestCatalog.items.size} ›").assertExists()
        assertEquals(1, onAllNodesWithText("Do baú").fetchSemanticsNodes().size, "no loose section above the cards")
    }

    @Test fun `AC-LAY-19 the list uses the seals of 8a - owned with name, locked as question marks`() = runScreenTest {
        setContent { ChessTierTheme(night = false) { CollectiblesScreen(JourneyProgress(JourneyProgress.initialFloors()), chestOwned = setOf(epicPieces.id)) } }
        waitForIdle()
        onNodeWithText("Do baú").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("COLECIONÁVEIS · BAÚ").assertExists()
        onNodeWithText("Peças de Igor").performScrollTo().assertExists()
        assertEquals(ChestCatalog.items.size - 1, onAllNodesWithText("???").fetchSemanticsNodes().size)
        onNodeWithText("1 de ${ChestCatalog.items.size}").assertExists()
    }

    @Test fun `AC-LAY-19 the scope files use only what exists - no drawn chest, fixed colour, scrim, round corner, rarity colour or tab dot`() {
        val root = File("src/commonMain/kotlin/app/chesstier/ui")
        val forbidden = listOf("Color(0x", "RoundedCornerShape", "CircleShape", "ChestBox", "rarityColor", "colors.accent", "colors.good", "alpha = 0.55f", ".shadow(", "dropShadow", " Shadow(", "blur(", "collectiblesNew", "NewDot")
        listOf("chest/ChestViews.kt", "BottomBar.kt").forEach { path ->
            val source = File(root, path).readText()
            forbidden.forEach { assertFalse(it in source, "$path uses $it") }
        }
        // CollectiblesScreen keeps the accent of the insignia placeholder from before (earnedBadge); the chest adds none of it.
        val collectibles = File(root, "badge/CollectiblesScreen.kt").readText()
        listOf("Color(0x", "RoundedCornerShape", "ChestCollection(").forEach { assertFalse(it in collectibles, "CollectiblesScreen uses $it") }
        assertTrue("SealCard(" in File(root, "chest/ChestViews.kt").readText(), "the list reuses the 8a seal")
    }
}

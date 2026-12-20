package app.chesstier.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import app.chesstier.data.PlayerProfile
import app.chesstier.journey.JourneyProgress
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import app.chesstier.ui.home.LEVEL_UP_CONTINUE_TAG
import app.chesstier.ui.home.LEVEL_UP_TAG
import app.chesstier.ui.home.LevelUpCelebration
import app.chesstier.ui.home.XP_BAR_TAG
import app.chesstier.ui.home.XP_GAIN_TAG
import app.chesstier.ui.home.XP_LEVEL_TAG
import app.chesstier.ui.home.XpGainToast
import app.chesstier.xp.AccountLevel
import app.chesstier.xp.LevelUp
import app.chesstier.xp.XpGain
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/**
 * #961, AC-TRE-25: nível e barra de XP na Início ao lado do Elo, "+N XP" animado e a celebração de subir de nível.
 * Prints em build/screenshots/xp-nivel (retrato, paisagem e fonte 1,3; dia e noite).
 */
@OptIn(ExperimentalTestApi::class)
class XpLevelScreenshotTest {
    private val out = File("build/screenshots/xp-nivel").apply { mkdirs() }
    private val home = app.chesstier.home.HomeUiState.from(
        PlayerProfile(name = "Tássio", estimatedRating = 512), JourneyProgress(), null, app.chesstier.lessons.LessonProgress(completed = 4), lessonsEntered = true,
    )
    private val noActions = HomeHubActions({}, {}, {}, {})
    private val level = AccountLevel.of(1_260) // nível 6, no meio da barra

    private fun shoot(name: String, night: Boolean, width: Int, height: Int, fontScale: Float, content: @Composable () -> Unit) {
        val scene = ImageComposeScene((width * 2), (height * 2), Density(2f, fontScale)) {
            ChessTierTheme(night = night) { CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground { content() } } }
        }
        repeat(10) { scene.render(it * 16_000_000L).close() }
        val image = scene.render(1_000_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        val shape = "${width}x$height" + if (fontScale == 1f) "" else "-fonte-1_3x"
        File(out, "$name-$shape-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
    }

    private fun everyShape(name: String, content: @Composable () -> Unit) {
        for (night in listOf(false, true)) {
            shoot(name, night, 360, 800, 1f, content)
            shoot(name, night, 360, 800, 1.3f, content)
            shoot(name, night, 800, 360, 1f, content)
        }
    }

    @Test fun homeAfterWithLevel() = everyShape("inicio-depois") { HomeHubContent(home, noActions, level = level) }

    @Test fun xpGain() = everyShape("mais-xp") { XpGainToast(XpGain(1, 47, 6, 6), onDone = {}) }

    @Test fun levelUp() = everyShape("subiu-de-nivel") { LevelUpCelebration(LevelUp(7, null), onContinue = {}) }

    /** AC-TRE-25: a Início mostra "Nível N" e a barra de XP, e o Elo continua ali ao lado. */
    @Test fun `AC-TRE-25 home shows the level and the xp bar next to the elo`() = runScreenTest {
        setContent { ChessTierTheme(night = false) { PaperBackground { HomeHubContent(home, noActions, level = level) } } }
        onNodeWithTag(XP_LEVEL_TAG).assertIsDisplayed()
        onNodeWithText("Nível 6").assertIsDisplayed()
        onNodeWithTag(XP_BAR_TAG).assertIsDisplayed()
        onNodeWithText("${level.xpInLevel} de ${level.xpForNext} XP").assertIsDisplayed()
        onNodeWithText("Elo", substring = true).assertIsDisplayed()
        val eloTop = onNodeWithText("Elo", substring = true).fetchSemanticsNode().boundsInRoot.top
        val barTop = onNodeWithTag(XP_BAR_TAG).fetchSemanticsNode().boundsInRoot.top
        assertTrue(kotlin.math.abs(eloTop - barTop) < 60f, "Elo e XP lado a lado (elo=$eloTop, xp=$barTop)")
    }

    /** AC-TRE-25: sem o nível (estado antigo) a Início fica como era. */
    @Test fun `AC-TRE-25 home without a level has no xp bar`() = runScreenTest {
        setContent { ChessTierTheme(night = false) { PaperBackground { HomeHubContent(home, noActions) } } }
        onNodeWithTag(XP_BAR_TAG).assertDoesNotExist()
    }

    /** AC-TRE-25: com Reduzir movimento o "+N XP" aparece com o valor final de uma vez. */
    @Test fun `AC-TRE-25 the gain shows the final value at once with reduce motion`() = runScreenTest {
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground { XpGainToast(XpGain(1, 47, 6, 6), onDone = {}) } } } }
        onNodeWithTag(XP_GAIN_TAG).assertIsDisplayed()
        onNodeWithText("+47 XP").assertIsDisplayed()
    }

    /** AC-TRE-25: subir de nível mostra o novo nível e o botão Continuar fecha a celebração. */
    @Test fun `AC-TRE-25 level up shows the new level and continues`() = runScreenTest {
        var continued = 0
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground { LevelUpCelebration(LevelUp(7, null), onContinue = { continued++ }) } } } }
        onNodeWithTag(LEVEL_UP_TAG, useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("Nível 7", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag(LEVEL_UP_CONTINUE_TAG, useUnmergedTree = true).performClick()
        kotlin.test.assertEquals(1, continued)
    }
}

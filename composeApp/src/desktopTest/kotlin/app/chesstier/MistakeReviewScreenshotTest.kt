package app.chesstier

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.board.MockChessnutBoard
import app.chesstier.mistakes.MistakeEntry
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.MistakeOriginCard
import app.chesstier.ui.lessons.MistakeReviewEmpty
import app.chesstier.ui.lessons.MistakeReviewScreen
import app.chesstier.ui.lessons.MistakeThemeList
import app.chesstier.ui.lessons.REVIEW_ALL_TAG
import app.chesstier.ui.lessons.REVIEW_BOARD_TAG
import app.chesstier.ui.lessons.THEME_LIST_TAG
import app.chesstier.ui.desktopBackHandler
import app.chesstier.ui.lessons.themeRowTag
import app.chesstier.mistakes.ThemeGroup
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.assertEquals
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/** #569: Treino livre screens (empty, done for today, and a position with its origin and theme), day and night, 360x640 at 1x and 1.3x font. */
@OptIn(ExperimentalTestApi::class)
class MistakeReviewScreenshotTest {
    private val out = File("build/screenshots/treino-livre").apply { mkdirs() }
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"

    private fun shoot(name: String, night: Boolean, fontScale: Float, content: @androidx.compose.runtime.Composable () -> Unit) {
        val density = 2f
        val scene = ImageComposeScene((360 * density).toInt(), (640 * density).toInt(), Density(density, fontScale)) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        repeat(10) { scene.render(it * 16_000_000L).close() }
        val image = scene.render(1_000_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name-${if (fontScale == 1f) "360x640" else "360x640-fonte-1_3x"}-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
    }

    private fun everyShape(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        for (night in listOf(false, true)) for (scale in listOf(1f, 1.3f)) shoot(name, night, scale, content)
    }

    @Test fun emptyStateExplainsAndOffersToPlay() =
        everyShape("vazio") { Column(Modifier.padding(16.dp)) { MistakeReviewEmpty(hasPending = false, onPlay = {}) } }

    @Test fun doneForTodayState() =
        everyShape("hoje-concluido") { Column(Modifier.padding(16.dp)) { MistakeReviewEmpty(hasPending = true, onPlay = {}) } }

    @Test fun originCardsOfEveryOrigin() {
        val entries = listOf(
            MistakeEntry("a", scholar, "h5f7", MistakeOrigin.GAME, "Sarah", "Erro grave na partida", 3, 1, listOf(5L), 6),
            MistakeEntry("b", scholar, "h5f7", MistakeOrigin.LESSON, "Sarah · O garfo", "Garfo", 1, 1, emptyList(), 1),
            MistakeEntry("c", scholar, "h5f7", MistakeOrigin.OPENING, "Defesa Siciliana", "Abertura", 1, 1, emptyList(), 1),
            MistakeEntry("d", scholar, "h5f7", MistakeOrigin.TACTICS, "Cravada", "Cravada", 1, 1, emptyList(), 1),
        )
        everyShape("origens") { Column(Modifier.padding(16.dp)) { entries.forEach { MistakeOriginCard(it, Modifier.padding(bottom = 8.dp)) } } }
    }

    @Test fun positionScreenShowsOriginAndTheme() = runBlocking {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also { it.initialize() }
        facade.reportMistake(MistakeOrigin.GAME, scholar, "h5f7", "Sarah", "Erro grave na partida")
        check(facade.startMistakeReview())
        everyShape("posicao") { MistakeReviewScreen(facade, onBack = {}, onPlay = {}, startReviewing = true) }
    }

    private val groups = listOf(
        ThemeGroup("Garfo", pending = 3, due = 2), ThemeGroup("Mate em 1", pending = 1, due = 1), ThemeGroup("Peça solta", pending = 4, due = 0),
    )

    /** AC-TRE-16 (#694): the theme list, day and night, 1x and 1.3x font. */
    @Test fun themeListShowsDueAndUpToDate() =
        everyShape("por-tema") { Column(Modifier.padding(16.dp)) { MistakeThemeList(groups, onPick = {}) } }

    /** AC-TRE-16: a theme with something due is tappable and picks that theme; "Revisar tudo" picks none; an up-to-date theme does nothing. */
    @Test fun tappingRowsPicksTheTheme() = runComposeUiTest {
        val picked = mutableListOf<String?>()
        setContent { ChessTierTheme(night = false) { PaperBackground { MistakeThemeList(groups, onPick = { picked += it }) } } }
        onNodeWithTag(themeRowTag("Garfo")).performClick()
        onNodeWithTag(themeRowTag("Peça solta")).performClick()
        onNodeWithTag(REVIEW_ALL_TAG).performClick()
        assertEquals(listOf<String?>("Garfo", null), picked)
        onNodeWithText("Revisar tudo (3)").assertExists()
        onNodeWithText("Em dia ✓").assertExists()
    }

    private fun facadeWithGarfo() = runBlocking {
        TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also {
            it.initialize()
            it.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Garfo")
        }
    }

    /** AC-AUL-39: print do Treino livre no andar 2 (Raffi), dia e noite. */
    @Test fun ac_aul_39_floor2Screenshots() {
        val facade = facadeWithGarfo()
        for (night in listOf(false, true)) shoot("treino-livre-andar2", night, 1f) {
            androidx.compose.runtime.CompositionLocalProvider(app.chesstier.ui.lessons.LocalLessonTutor provides app.chesstier.lessons.TutorLessons.RAFFI) {
                MistakeReviewScreen(facade, onBack = {}, onPlay = {})
            }
        }
    }

    /** AC-AUL-39: com o tutor do andar 2 fornecido pelo app, o Treino livre fala com o Raffi, não com a Sarah. */
    @Test fun ac_aul_39_mistakeReviewOnFloor2ShowsRaffi() = runComposeUiTest {
        val facade = facadeWithGarfo()
        setContent {
            androidx.compose.runtime.CompositionLocalProvider(app.chesstier.ui.lessons.LocalLessonTutor provides app.chesstier.lessons.TutorLessons.RAFFI) {
                ChessTierTheme(night = false) { PaperBackground { MistakeReviewScreen(facade, onBack = {}, onPlay = {}) } }
            }
        }
        waitForIdle()
        assertTrue(onAllNodesWithText("Raffi").fetchSemanticsNodes().isNotEmpty(), "AC-AUL-39: Raffi on the Treino livre")
        assertEquals(0, onAllNodesWithText("Sarah").fetchSemanticsNodes().size, "AC-AUL-39: no Sarah on floor 2")
    }

    /** AC-TRE-16: "Voltar" da tela, no meio da revisão de um tema, volta à LISTA de temas e não sai do Treino livre. */
    @Test fun screenBackInTheMiddleOfAThemeReturnsToTheList() = runComposeUiTest {
        val facade = facadeWithGarfo()
        var left = false
        setContent { ChessTierTheme(night = false) { PaperBackground { MistakeReviewScreen(facade, onBack = { left = true }, onPlay = {}) } } }
        onNodeWithTag(themeRowTag("Garfo")).performClick()
        waitForIdle()
        onNodeWithTag(REVIEW_BOARD_TAG).assertExists()
        onNodeWithText("Voltar").performClick()
        waitForIdle()
        onNodeWithTag(THEME_LIST_TAG).assertExists()
        assertEquals(false, left, "Voltar na revisão não pode sair do Treino livre")
        onNodeWithText("Voltar").performClick() // na lista, Voltar sai de verdade
        assertTrue(left)
    }

    /** AC-TRE-16: o Voltar do sistema (Back) no meio da revisão também volta à lista, e na lista cai para o Back da navegação. */
    @Test fun systemBackInTheMiddleOfAThemeReturnsToTheList() = runComposeUiTest {
        val facade = facadeWithGarfo()
        desktopBackHandler = null
        setContent { ChessTierTheme(night = false) { PaperBackground { MistakeReviewScreen(facade, onBack = {}, onPlay = {}) } } }
        onNodeWithTag(themeRowTag("Garfo")).performClick()
        waitForIdle()
        onNodeWithTag(REVIEW_BOARD_TAG).assertExists()
        val handler = assertNotNull(desktopBackHandler, "a revisão de um tema tem de tomar o Back do sistema")
        handler()
        waitForIdle()
        onNodeWithTag(THEME_LIST_TAG).assertExists()
        assertNull(desktopBackHandler, "na lista o Back é da navegação do app")
    }

    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private fun facadeWithTwoThemes() = runBlocking {
        TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also {
            it.initialize()
            it.reportMistake(MistakeOrigin.PUZZLE, start, "e2e4", "", "Cravada")
            it.reportMistake(MistakeOrigin.PUZZLE, scholar, "h5f7", "", "Garfo")
        }
    }

    /** AC-TRE-16 (#694): depois de Voltar, tocar noutro tema abre ESSE tema, não o que ficou aberto antes. */
    @Test fun tappingAnotherThemeAfterBackOpensThatTheme() = runComposeUiTest {
        val facade = facadeWithTwoThemes()
        setContent { ChessTierTheme(night = false) { PaperBackground { MistakeReviewScreen(facade, onBack = {}, onPlay = {}) } } }
        onNodeWithTag(themeRowTag("Garfo")).performClick()
        waitForIdle()
        assertEquals("Garfo", facade.reviewedMistake()?.theme)
        onNodeWithText("Voltar").performClick()
        waitForIdle()
        onNodeWithTag(THEME_LIST_TAG).assertExists()
        onNodeWithTag(themeRowTag("Cravada")).performClick()
        waitForIdle()
        onNodeWithTag(REVIEW_BOARD_TAG).assertExists()
        assertEquals("Cravada", facade.reviewedMistake()?.theme)
        assertEquals(start, facade.puzzleRun.value?.fen)
    }

    /** AC-TRE-16: com uma partida livre aberta, tocar num tema abre a revisão mesmo assim e a partida continua salva. */
    @Test fun tappingAThemeWithAFreeGameOpenStillOpensTheReview() = runComposeUiTest {
        val facade = facadeWithTwoThemes()
        runBlocking { facade.startGame(app.chesstier.game.PlayerColor.WHITE) }
        check(facade.gameActive.value) { "the free game has to be open for this test" }
        setContent { ChessTierTheme(night = false) { PaperBackground { MistakeReviewScreen(facade, onBack = {}, onPlay = {}) } } }
        onNodeWithTag(themeRowTag("Garfo")).performClick()
        waitForIdle()
        onNodeWithTag(REVIEW_BOARD_TAG).assertExists()
        assertEquals("Garfo", facade.reviewedMistake()?.theme)
        assertTrue(facade.gameActive.value, "a partida continua aberta e salva")
    }

    /** AC-TRE-16: "Revisar tudo" com partida aberta também abre. */
    @Test fun reviewAllWithAFreeGameOpenStillOpensTheReview() = runComposeUiTest {
        val facade = facadeWithTwoThemes()
        runBlocking { facade.startGame(app.chesstier.game.PlayerColor.WHITE) }
        check(facade.gameActive.value)
        setContent { ChessTierTheme(night = false) { PaperBackground { MistakeReviewScreen(facade, onBack = {}, onPlay = {}) } } }
        onNodeWithTag(REVIEW_ALL_TAG).performClick()
        waitForIdle()
        onNodeWithTag(REVIEW_BOARD_TAG).assertExists()
        assertTrue(facade.gameActive.value)
    }
}

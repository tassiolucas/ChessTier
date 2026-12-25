package app.chesstier.home

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.data.PlayerProfile
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.LessonProgress
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.EncodedImageFormat

/**
 * AC-LAY-17 (#942): o Início tem 3 botões grandes para começar a jogar: continuar as Lições (destacado),
 * Academia e Jogo livre. Pedido do Tássio no iPad, 19/12/2026: "o menu iniciar precisa de algumas opções para a pessoa iniciar a jogar".
 */
@OptIn(ExperimentalTestApi::class)
class HomePlayButtonsTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun state(trail: LessonProgress, entered: Boolean = false) =
        HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 300), JourneyProgress(), null, trail, lessonsEntered = entered)

    private fun withHome(
        state: HomeUiState, actions: HomeHubActions, widthDp: Float = 412f, heightDp: Float = 892f, fontScale: Float = 1f,
        shot: String? = null, check: androidx.compose.ui.test.SkikoComposeUiTest.() -> Unit,
    ) = runSkikoComposeUiTest(size = Size(widthDp * 2f, heightDp * 2f), density = Density(2f, fontScale)) {
        mainClock.autoAdvance = false
        setContent { ChessTierTheme(night = true) { PaperBackground { HomeHubContent(state, actions) } } }
        repeat(4) { mainClock.advanceTimeBy(250) }
        if (shot != null) File(out, "$shot.png").writeBytes((org.jetbrains.skia.Image.makeFromBitmap(captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
        check()
    }

    @Test
    fun acLay17NewProfileOffersStartLessonsAcademyAndFreePlay() {
        withHome(state(LessonProgress()), HomeHubActions({}, {}, {}, {}), shot = "inicio-botoes-retrato") {
            onNodeWithTag("home-play-lessons").assertIsDisplayed().assertTextEquals("Iniciar Lições")
            onNodeWithTag("home-play-academy").assertIsDisplayed().assertTextEquals("Ir para a Academia")
            onNodeWithTag("home-play-free").assertIsDisplayed().assertTextEquals("Iniciar Jogo Livre")
        }
    }

    @Test
    fun acLay17MainButtonContinuesFromTheNextLessonOfSarah() {
        withHome(state(LessonProgress(completed = 4), entered = true), HomeHubActions({}, {}, {}, {})) {
            onNodeWithTag("home-play-lessons").assertTextEquals("Continuar: Lição 5 da Sarah")
        }
    }

    @Test
    fun acLay17EachButtonGoesToItsOwnScreen() {
        val taps = mutableListOf<String>()
        val actions = HomeHubActions(
            {}, { taps += "map" }, {}, {},
            onContinueLesson = { taps += "lesson" }, onOpenAcademy = { taps += "academy" }, onStartFreePlay = { taps += "free" },
        )
        withHome(state(LessonProgress(completed = 4), entered = true), actions) {
            onNodeWithTag("home-play-lessons").performClick()
            onNodeWithTag("home-play-academy").performClick()
            onNodeWithTag("home-play-free").performClick()
        }
        assertEquals(listOf("lesson", "academy", "free"), taps)
    }

    @Test
    fun acLay17FinishedTrailKeepsTheMainButtonOnTheLessonList() {
        val taps = mutableListOf<String>()
        val actions = HomeHubActions({}, { taps += "map" }, {}, {}, onContinueLesson = { taps += "lesson" })
        withHome(state(LessonProgress(completed = 15), entered = true), actions) {
            onNodeWithTag("home-play-lessons").assertTextEquals("Desafio da Sarah").performClick() // AC-AUL-49: the 15 done, the challenge is what is left
        }
        assertEquals(listOf("map"), taps)
    }

    private fun floor(n: Int) = JourneyProgress(List(n - 1) { app.chesstier.journey.FloorProgress.Won } + app.chesstier.journey.FloorProgress.Unlocked + List(12 - n) { app.chesstier.journey.FloorProgress.Locked })

    private fun stateOn(floor: Int, floorTrail: LessonProgress) =
        HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 900), floor(floor), null, LessonProgress(completed = 15), floorTrail = floorTrail)

    @Test
    fun acAul49FromFloorTwoOnTheMainButtonNamesTheTutorOfTheFloor() {
        withHome(stateOn(2, LessonProgress(completed = 6)), HomeHubActions({}, {}, {}, {}), shot = "inicio-andar-2") {
            onNodeWithTag("home-play-lessons").assertTextEquals("Continuar: Lição 7 do Raffi")
        }
        withHome(stateOn(3, LessonProgress()), HomeHubActions({}, {}, {}, {})) {
            onNodeWithTag("home-play-lessons").assertTextEquals("Continuar: Lição 1 da Carol")
        }
        withHome(stateOn(12, LessonProgress(completed = 15)), HomeHubActions({}, {}, {}, {}), shot = "inicio-andar-12-desafio") {
            onNodeWithTag("home-play-lessons").assertTextEquals("Desafio do Fabiano")
        }
    }

    @Test
    fun acAul51JourneyDoneSendsTheMainButtonToTheMap() {
        val taps = mutableListOf<String>()
        val done = HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 3000), JourneyProgress(List(12) { app.chesstier.journey.FloorProgress.Won }), null, LessonProgress(completed = 15), floorTrail = LessonProgress(completed = 15))
        withHome(done, HomeHubActions({}, { taps += "map" }, {}, {}, onContinueLesson = { taps += "lesson" }), shot = "inicio-jornada-concluida") {
            onNodeWithTag("home-play-lessons").assertTextEquals("Jornada concluída: rever os andares").performClick()
        }
        assertEquals(listOf("map"), taps)
    }

    @Test
    fun acLay17ButtonsFitInPortraitLandscapeAndFont1x3() {
        val s = state(LessonProgress(completed = 4), entered = true)
        val cases = listOf(
            Triple("retrato-fonte1,3", 412f to 892f, 1.3f),
            Triple("paisagem", 914f to 411f, 1f),
            Triple("paisagem-fonte1,3", 914f to 411f, 1.3f),
            Triple("ipad-retrato", 820f to 1180f, 1.3f),
            Triple("ipad-paisagem", 1180f to 820f, 1.3f),
        )
        // Cada tamanho grava o print antes de conferir; as falhas são reunidas para o print de todos os tamanhos existir mesmo no vermelho.
        val failures = mutableListOf<String>()
        for ((name, size, font) in cases) {
            runCatching {
                withHome(s, HomeHubActions({}, {}, {}, {}), size.first, size.second, font, shot = "inicio-botoes-$name") {
                    for (tag in listOf("home-play-lessons", "home-play-academy", "home-play-free")) {
                        // Em paisagem baixa o Início rola (o relógio manual não anima a rolagem): o botão existe, inteiro, com alvo de toque >= 48 dp.
                        onNodeWithTag(tag).assertExists().assertHeightIsAtLeast(48.dp)
                    }
                }
            }.onFailure { failures += "$name: ${it.message?.lineSequence()?.first()}" }
        }
        assertEquals(emptyList(), failures)
    }
}

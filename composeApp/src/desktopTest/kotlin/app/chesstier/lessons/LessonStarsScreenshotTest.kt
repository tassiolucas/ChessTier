package app.chesstier.lessons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.chesstier.journey.EloChange
import app.chesstier.runScreenTest
import app.chesstier.stars.Combo
import app.chesstier.stars.StarBook
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.ComboBadge
import app.chesstier.ui.lessons.LessonCompleteScreen
import app.chesstier.ui.lessons.LessonsContent
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlin.test.assertEquals

/** AC-AUL-45 e AC-TRE-26 (#963): estrelas na conclusão (uma a uma; Reduzir movimento = quadro final), na lista por lição, total do andar, e o indicador de combo. */
@OptIn(ExperimentalTestApi::class)
class LessonStarsScreenshotTest {
    private val out = File("build/screenshots/stars").apply { mkdirs() }

    private fun androidx.compose.ui.test.ComposeUiTest.print(name: String) =
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(out, "$name.png"))

    @Test fun completionShowsEarnedStarsAtOnceWithReducedMotion() = runScreenTest {
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground {
            LessonCompleteScreen("Lição 2", EloChange(612, 622, false), "Lição 3 liberada", onContinue = {}, stars = 2)
        } } } }
        waitForIdle()
        onNodeWithContentDescription("2 de 3 estrelas").assertExists()
        print("conclusao-2-estrelas")
    }

    @Test fun completionLightsStarsOneByOneWithMotion() = runScreenTest {
        mainClock.autoAdvance = false
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides false) { PaperBackground {
            LessonCompleteScreen("Lição 2", null, null, onContinue = {}, stars = 3)
        } } } }
        mainClock.advanceTimeBy(100)
        onNodeWithContentDescription("Sem estrelas ainda").assertExists()
        mainClock.advanceTimeBy(800)
        onNodeWithContentDescription("1 de 3 estrelas").assertExists()
        mainClock.advanceTimeBy(500)
        onNodeWithContentDescription("2 de 3 estrelas").assertExists()
        mainClock.advanceTimeBy(500)
        onNodeWithContentDescription("3 de 3 estrelas").assertExists()
    }

    @Test fun noStarsRowWhenThereIsNothingToShow() = runScreenTest {
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonCompleteScreen("Treino", null, null, onContinue = {}) } } }
        waitForIdle()
        assertEquals(0, onAllNodesWithContentDescription("Sem estrelas ainda").fetchSemanticsNodes().size)
    }

    @Test fun listShowsBestStarsPerLessonAndTheFloorTotal() = runScreenTest {
        val book = StarBook().record("sarah", 1, 3).record("sarah", 2, 2)
        setContent { ChessTierTheme(night = false) { Box(Modifier.size(390.dp, 900.dp)) {
            LessonsContent(TutorLessons.SARAH, LessonProgress(completed = 2, firstSteps = true), onOpenStop = {}, onBack = {}, stars = book)
        } } }
        waitForIdle()
        onNodeWithContentDescription("3 de 3 estrelas").assertExists()
        onNodeWithContentDescription("2 de 3 estrelas").assertExists()
        onNodeWithContentDescription("5 de 45 estrelas neste andar").assertExists()
        print("lista-com-estrelas")
    }

    @Test fun comboBadgeAppearsFromX2() = runScreenTest {
        var combo by androidx.compose.runtime.mutableStateOf(Combo().hit())
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { ComboBadge(combo) } } }
        waitForIdle()
        assertEquals(0, onAllNodesWithContentDescription("Combo de 1 acertos seguidos").fetchSemanticsNodes().size)
        combo = combo.hit().hit(); waitForIdle()
        onNodeWithContentDescription("Combo de 3 acertos seguidos").assertExists()
        print("combo-x3")
        combo = combo.miss(); waitForIdle()
        assertEquals(0, onAllNodesWithContentDescription("Combo de 3 acertos seguidos").fetchSemanticsNodes().size)
    }
}

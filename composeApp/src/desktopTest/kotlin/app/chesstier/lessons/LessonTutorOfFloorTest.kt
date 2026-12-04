package app.chesstier.lessons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.lessons.LessonsContent
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * #820, AC-AUL-23 (o tutor conduz as lições do andar dele) e AC-VOZ-16 (cada tutor é adversário liberado depois do outro; sem voz gravada, só texto):
 * abrir uma lição do andar N mostra o tutor do andar N, nunca a Sarah; o cabeçalho e a descrição da lista também são do andar.
 */
@OptIn(ExperimentalTestApi::class)
class LessonTutorOfFloorTest {
    @Test fun openingARaffiLessonShowsRaffiNotSarah() = runComposeUiTest {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize(); facade.completeFirstSteps(); facade.confirmDevMode() } // Dev Mode só abre o andar 2
        val trail = TutorLessons.RAFFI
        check(runBlocking { facade.startTrailPuzzle(trail.lessons.first(), trail) })
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, trail.lessons.first()) {} } } }
        // Relógio de parede: o waitUntil do Compose usa o relógio do teste e travaria, em vez de reprovar, se o tutor nunca aparecer.
        val end = System.currentTimeMillis() + 20_000
        while (onAllNodesWithText("Raffi").fetchSemanticsNodes().isEmpty() && System.currentTimeMillis() < end) { mainClock.advanceTimeBy(50); Thread.sleep(50) }
        check(onAllNodesWithText("Raffi").fetchSemanticsNodes().isNotEmpty()) { "the floor 2 tutor (Raffi) must be on screen" }
        assertEquals(0, onAllNodesWithText("Sarah").fetchSemanticsNodes().size, "Sarah must not tutor floor 2")
    }

    @Test fun listHeaderAndDescriptionBelongToTheFloor() = runComposeUiTest {
        setContent { ChessTierTheme(night = false) { Box(Modifier.size(390.dp, 900.dp)) { LessonsContent(TutorLessons.RAFFI, LessonProgress(completed = 0), onOpenStop = {}, onBack = {}) } } }
        waitForIdle()
        onNodeWithText("ANDAR 2 · ELO 400–800").assertExists()
        assertEquals(0, onAllNodesWithText("ANDAR 1 · ELO 0–400").fetchSemanticsNodes().size)
        // "A cravada" não herda a descrição da lição 2 da Sarah (cavalo e peão).
        assertEquals(0, onAllNodesWithText("o salto em L do cavalo e o peão que captura na diagonal").fetchSemanticsNodes().size)
        onNodeWithText("a peça atacada não pode sair: atrás dela há uma peça mais valiosa", substring = true).assertExists()
    }
}

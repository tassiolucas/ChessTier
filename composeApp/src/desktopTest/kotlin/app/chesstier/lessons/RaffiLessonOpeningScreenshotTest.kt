package app.chesstier.lessons

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.qa.DebugSeed
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test

/**
 * #844 QA (AC-VOZ-16, AC-TUT-12): o caminho real de "Começar as lições": o Raffi é apresentado (banner) e a lição 1 abre.
 * Aqui sem o catálogo injetado: a tela carrega o dele sozinha (ProvideLessonVoice), e a fala de abertura tem de aparecer no balão.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class RaffiLessonOpeningScreenshotTest {
    @Test fun afterThePresentationLesson1OpensWithRaffisOpeningLine() = runComposeUiTest {
        val store = InMemoryKeyValueStore()
        runBlocking { DebugSeed(floor = 2, firstSteps = true).apply(store) }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize(); facade.markIntroVideoSeen("raffi") }
        val trail = TutorLessons.RAFFI
        val stop = trail.lessons.first()
        check(runBlocking { facade.startTrailPuzzle(stop, trail) })
        val history = java.util.concurrent.CopyOnWriteArrayList<String>()
        val collector = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default)
        collector.launch { facade.lessonShown.collect { if (it != null) history += it } }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } } }
        val end = System.currentTimeMillis() + 15_000
        fun shown() = onAllNodesWithText("Garfo do cavalo", substring = true).fetchSemanticsNodes().isNotEmpty()
        while (!shown() && System.currentTimeMillis() < end) { mainClock.advanceTimeBy(50); Thread.sleep(30) }
        check(shown()) { "a abertura do Raffi não apareceu; lessonShown=${facade.lessonShown.value}" }
        collector.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        // A abertura é a primeira fala: o "Sua vez" genérico não pode piscar antes (o catálogo do tutor ainda carregando) nem tomar o lugar dela.
        check(history.firstOrNull()?.contains("Garfo do cavalo") == true) { "a primeira fala da lição 1 do Raffi tem de ser a abertura dele; falas na ordem: $history" }
    }
}

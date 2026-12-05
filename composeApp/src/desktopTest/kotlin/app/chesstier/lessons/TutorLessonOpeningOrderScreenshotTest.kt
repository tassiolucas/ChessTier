package app.chesstier.lessons

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.test.ExperimentalTestApi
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-VOZ-16 e AC-TUT-12 (regressão do #874, catálogo fora da Main): em todo tutor dos andares 2 a 12, a primeira fala da lição 1 é a abertura
 * dele, vinda do catálogo real carregado pela própria tela; o "Sua vez" genérico não pode piscar antes nem tomar o lugar dela.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class TutorLessonOpeningOrderScreenshotTest {
    private val tutors = listOf(
        2 to TutorLessons.RAFFI, 3 to TutorLessons.CAROL, 4 to TutorLessons.ROBERTO, 5 to TutorLessons.LYGIA, 6 to TutorLessons.VITOR,
        7 to TutorLessons.KAMILA, 8 to TutorLessons.LAURA, 9 to TutorLessons.THIELE, 10 to TutorLessons.IGOR, 11 to TutorLessons.RAPHAEL,
        12 to TutorLessons.FABIANO,
    )

    @Test fun everyTutorOpensLesson1WithHisOwnOpeningLine() {
        val failures = tutors.mapNotNull { (floor, trail) -> runCatching { openingOrderOf(floor, trail) }.exceptionOrNull()?.message }
        check(failures.isEmpty()) { failures.joinToString("\n") }
    }

    private fun openingOrderOf(floor: Int, trail: TutorLessons) = runComposeUiTest {
        val catalog = LessonLines.parse(File("src/commonMain/composeResources/files/coach/${trail.tutorId}/pt-BR.json").readText())
        val stop = trail.lessons.first()
        val openings = catalog.lines(stop.number, LessonMoment.OPEN).ifEmpty { catalog.general(LessonMoment.OPEN) }
        check(openings.isNotEmpty()) { "${trail.tutorId}: o catálogo não tem abertura para a lição 1" }
        val store = InMemoryKeyValueStore()
        runBlocking { DebugSeed(floor = floor, firstSteps = true).apply(store) }
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), progress = LocalProgressRepository(store), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize(); facade.markIntroVideoSeen(trail.tutorId) }
        check(runBlocking { facade.startTrailPuzzle(stop, trail) }) { "${trail.tutorId}: a lição 1 não abriu" }
        val history = CopyOnWriteArrayList<String>()
        val collector = CoroutineScope(Dispatchers.Default)
        collector.launch { facade.lessonShown.collect { if (it != null) history += it } }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } } }
        val end = System.currentTimeMillis() + 15_000
        while (history.isEmpty() && System.currentTimeMillis() < end) { mainClock.advanceTimeBy(50); Thread.sleep(30) }
        repeat(20) { mainClock.advanceTimeBy(50); Thread.sleep(30) } // dá tempo de um "Sua vez" tardio aparecer, se houvesse
        collector.coroutineContext[Job]?.cancel()
        assertEquals(true, history.firstOrNull() in openings, "${trail.tutorId}: a primeira fala da lição 1 tem de ser a abertura dele; falas na ordem: $history")
        assertEquals(false, history.any { it.startsWith("Sua vez") }, "${trail.tutorId}: 'Sua vez' antes/depois da abertura: $history")
    }
}

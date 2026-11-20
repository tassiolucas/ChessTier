package app.chesstier.lessons

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.ChessTierApp
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * #528: on floor 1 Sarah only exists on exam day. Walks every floor 1 screen (Início, mapa de aulas, lista de aulas, aulas de
 * quebra-cabeça e todas as partidas de aula) at several points of the trail before the exam and fails if any text or
 * content description says "Sarah" (this covers the coach_sara portrait, whose description is "Retrato de Sarah").
 */
@OptIn(ExperimentalTestApi::class)
class FloorOneNoSarahBeforeExamDayTest {
    private fun facade(completed: Int): TrainingFacade {
        val repo = InMemoryProgressRepository()
        runBlocking { repo.saveLessonProgress(TutorLessons.SARAH.tutorId, LessonProgress(completed = completed)) }
        return TrainingFacade(random = Random(1), board = SimulatedChessnutBoard(connected = false), progress = repo)
    }

    /** Everything a screen says to the player or to a screen reader. */
    private fun ComposeUiTest.spoken(): List<String> =
        onRoot(useUnmergedTree = true).fetchSemanticsNode().let { root ->
            buildList {
                fun walk(node: androidx.compose.ui.semantics.SemanticsNode) {
                    node.config.getOrNull(SemanticsProperties.Text)?.forEach { add(it.text) }
                    node.config.getOrNull(SemanticsProperties.ContentDescription)?.forEach { add(it) }
                    node.children.forEach(::walk)
                }
                walk(root)
            }
        }

    private fun ComposeUiTest.assertNoSarah(where: String) {
        repeat(40) { mainClock.advanceTimeBy(50); Thread.sleep(10) }
        val said = spoken()
        val hits = said.filter { it.contains("Sarah", ignoreCase = true) || it.contains("coach_sara") }
        assertTrue(hits.isEmpty(), "Sarah before exam day on $where: $hits\n" + onRoot(useUnmergedTree = true).printToString(maxDepth = 60))
        assertTrue(said.isNotEmpty(), "$where rendered nothing")
    }

    private fun ComposeUiTest.show(facade: TrainingFacade, stack: BackStack) {
        mainClock.autoAdvance = false
        setContent { ChessTierApp(facade, initialStack = stack, introEnabled = false) }
    }

    private val beforeExam = listOf(0, 4, 8, TutorLessons.STOPS - 1)

    @Test fun homeAndLessonsMapAndLessonsList() {
        for (done in beforeExam) {
            for ((name, stack) in listOf(
                "Início" to BackStack(),
                "mapa de aulas" to BackStack().selectTab(Destination.LessonsMap),
                "lista de aulas" to BackStack().push(Destination.TutorLessons),
            )) runComposeUiTest { show(facade(done), stack); assertNoSarah("$name, $done aulas feitas") }
        }
    }

    @Test fun everyLessonMatchAndPuzzle() {
        for (done in beforeExam) {
            for (stop in TutorLessons.SARAH.lessons) {
                if (stop.kind is LessonFormat.Puzzles) {
                    runComposeUiTest { show(facade(done), BackStack().push(Destination.TutorLessons).push(Destination.PlayLesson(stop.number))); assertNoSarah("aula ${stop.number} (quebra-cabeça), $done feitas") }
                } else {
                    runComposeUiTest {
                        val f = facade(done)
                        f.beginTrailMatch(stop, TutorLessons.SARAH)
                        show(f, BackStack().push(Destination.TutorLessons).push(Destination.Match()))
                        assertNoSarah("aula ${stop.number} (partida), $done feitas")
                    }
                }
            }
        }
    }

    /** Positive control: the walker does see Sarah in her exam, so a green run above means something. */
    @Test fun examDayStillShowsSarah() = runComposeUiTest {
        val f = facade(TutorLessons.STOPS)
        f.beginChallenge(1)
        show(f, BackStack().push(Destination.Match("sarah")))
        repeat(40) { mainClock.advanceTimeBy(50); Thread.sleep(10) }
        assertTrue(spoken().any { it.contains("Sarah") }, "exam day lost Sarah: ${spoken()}")
    }
}

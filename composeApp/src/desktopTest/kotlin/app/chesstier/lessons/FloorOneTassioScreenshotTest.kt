package app.chesstier.lessons

import app.chesstier.TrainingFacade
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.renderApp
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** #528 prints: map, lessons list and lesson match with Tutor Tássio (aula 9 done = 8), and exam day with Sarah. */
class FloorOneTassioScreenshotTest {
    private val out = File("build/screenshots/528")

    private fun facade(completed: Int) = TrainingFacade(
        random = Random(1), board = SimulatedChessnutBoard(connected = false),
        progress = InMemoryProgressRepository().also { r -> runBlocking { r.saveLessonProgress("sarah", LessonProgress(completed = completed)) } },
    )

    private fun shoot(name: String, completed: Int, stack: BackStack, prepare: (TrainingFacade) -> Unit = {}) {
        val f = facade(completed).also(prepare)
        val file = File(out, "$name.png")
        renderApp(f, stack, file)
        assertTrue(file.length() > 0, name)
    }

    @Test fun prints() {
        shoot("mapa-aulas", 8, BackStack().selectTab(Destination.LessonsMap))
        shoot("lista-aulas", 8, BackStack().push(Destination.TutorLessons))
        val stop = TutorLessons.SARAH.lessons.first { it.number == 9 }
        shoot("partida-aula-9", 8, BackStack().push(Destination.TutorLessons).push(Destination.Match())) { it.beginTrailMatch(stop, TutorLessons.SARAH) }
        shoot("dia-da-prova-mapa", TutorLessons.STOPS, BackStack().selectTab(Destination.LessonsMap))
        shoot("dia-da-prova-partida", TutorLessons.STOPS, BackStack().push(Destination.Match("sarah"))) { it.beginChallenge(1) }
    }
}

package app.chesstier.academy.training

import app.chesstier.TrainingFacade
import app.chesstier.academy.openings.Grade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.renderApp
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** #491: the screens the student lands on after "Continuar" (ficha, list, Academia) draw with the Bird review saved. */
// AC-TRE-05 (#491): as telas de destino do "Continuar" (ficha da Bird, lista, Academia) desenham sem exceção.
class TrainingAfterFinishTest {
    @Test fun screensAfterFinishingBirdDraw() {
        listOf(Grade.PASS, Grade.FAIL).forEach { grade ->
            val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
            runBlocking {
                facade.initialize()
                facade.openingReviews.record("bird", grade, 20_000)
                facade.awardAcademyTraining()
            }
            listOf(
                BackStack(Destination.Academy, listOf(Destination.OpeningsList, Destination.OpeningFicha("bird"))),
                BackStack(Destination.Academy, listOf(Destination.OpeningsList)),
                BackStack(Destination.Academy),
                BackStack(Destination.Academy, listOf(Destination.OpeningsList, Destination.OpeningFicha("bird"), Destination.OpeningTrain("bird"))),
            ).forEachIndexed { i, stack ->
                val file = File("build/screenshots/after-finish/$grade-$i.png")
                renderApp(facade, stack, file)
                assertTrue(file.length() > 0)
            }
        }
    }
}

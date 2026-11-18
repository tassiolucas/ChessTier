package app.chesstier.training.pack

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val dir = File("../composeApp/src/commonMain/composeResources/files/training/openings")

class ShippedTrainingPackTest {
    private val pack by lazy { assertNotNull(TrainingPackReader.parse(File(dir, "nimzo-india-rubinstein.json").readText())) }

    @Test fun nimzoPackIsValid() = assertEquals(emptyList(), TrainingPackCheck.problems(pack))

    @Test fun nimzoPackExplainsEveryStudentMove() {
        val studentMoves = pack.lines.sumOf { l -> l.moves.filterIndexed { i, _ -> (i % 2 == 0) == (pack.side == PackSide.WHITE) }.size }
        assertTrue(studentMoves >= 10)
        assertEquals(studentMoves, TrainingCards.of(pack).size)
        assertTrue(TrainingCards.of(pack).all { it.why.length >= 20 })
    }

    @Test fun nimzoPackRunsInTheLineTrainer() {
        val ficha = assertNotNull(pack.toFicha())
        assertNotNull(app.chesstier.academy.openings.LineTrainer.of(ficha, app.chesstier.academy.openings.FichaSide.BLACK))
    }
}

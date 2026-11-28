package app.chesstier.training.session

import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/**
 * #556: the emulator scenario `academy-flow` (scripts/emulator/scenarios.sh) plays the Bird pack to the end. The app was
 * never the problem (the old wait for "FLASHCARDS"/"Linha dominada" targeted strings nothing shows); this pins the
 * route the scenario plays: three runs (guided, alone, repeat) of the main line, five cards of the pile, then the end.
 */
class BirdEmulatorLineTest {
    private val line = listOf("f2" to "f4", "g1" to "f3", "e2" to "e3")
    private val cards = line + listOf("f1" to "e2", "e1" to "g1")

    private fun flow(): TrainingFlow {
        val pack = assertNotNull(TrainingPackReader.parse(File("../composeApp/src/commonMain/composeResources/files/training/openings/bird.json").readText()))
        return TrainingFlow(pack, assertNotNull(TrainingSession.of(pack)))
    }

    private fun TrainingFlow.playAll(moves: List<Pair<String, String>>) = moves.forEach { (from, to) ->
        assertIs<TrainingAnswer.Right>(play(from, to), "$from$to in ${stage}")
        while (settling != null) settled()
    }

    @Test fun playingTheLineThreeTimesAndTheFiveCardsReachesTheEnd() {
        val f = flow()
        f.start(); while (f.settling != null) f.settled()
        listOf(TrainingStage.GUIDED, TrainingStage.ALONE, TrainingStage.REPEAT).forEach {
            assertEquals(it, f.stage)
            f.playAll(line)
        }
        assertEquals(TrainingStage.PILE, f.stage)
        assertEquals(5, assertIs<TrainingView.Card>(f.view()).counts.values.sum())
        f.playAll(cards)
        assertEquals(TrainingStage.DONE, f.stage)
        assertIs<TrainingView.Done>(f.view())
    }
}

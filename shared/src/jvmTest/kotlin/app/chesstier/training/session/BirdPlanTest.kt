package app.chesstier.training.session

import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * The emulator scenario (#491) plays the Bird training by tapping squares; `scripts/emulator/bird-plan.txt` is what it plays:
 * one line "run <from><to>..." for the guided, alone and repeat runs (the same moves) and one "card <from><to>" per card of the pile, in pile order.
 * This test keeps the file equal to what the shipped pack asks for.
 */
// AC-TRE-05 (#491): o roteiro do emulador (bird-plan.txt) tem de ser igual ao pacote da Bird que vai no APK.
class BirdPlanTest {
    private val pack = assertNotNull(TrainingPackReader.parse(File("../composeApp/src/commonMain/composeResources/files/training/openings/bird.json").readText()))

    private fun plan(): String {
        val s = assertNotNull(TrainingSession.of(pack))
        s.acknowledgeIntro()
        val run = buildList { repeat(3) { add(s.lineMove!!.let { m -> m.from + m.to }) ; s.play(s.lineMove!!) } }
        repeat(3) { s.play(s.lineMove!!) } // alone
        repeat(3) { s.play(s.lineMove!!) } // repeat
        check(s.stage == TrainingStage.PILE) { "stage ${s.stage}" }
        val cards = buildList { while (s.stage == TrainingStage.PILE) { val m = s.lineMove!!; add(m.from + m.to); s.play(m) } }
        return "run ${run.joinToString(" ")}\n" + cards.joinToString("\n") { "card $it" } + "\n"
    }

    @Test fun planMatchesTheShippedPack() = assertEquals(plan(), File("../scripts/emulator/bird-plan.txt").readText())
}

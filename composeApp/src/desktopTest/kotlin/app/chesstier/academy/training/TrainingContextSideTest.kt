package app.chesstier.academy.training

import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** #486: the board's side is the pack's, whatever the caller's subject says; the screen has no side parameter of its own. */
class TrainingContextSideTest {
    private fun pack(id: String) = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/$id.json").readText())!!
    private fun flow(id: String) = pack(id).let { TrainingFlow(it, checkNotNull(TrainingSession.of(it))) }
    private val subject = TrainingSubject("x", "Título", "lances", "Nível 1")

    @Test fun blackPackGivesBlackContext() {
        val f = flow("siciliana-najdorf")
        assertEquals(PackSide.BLACK, pack("siciliana-najdorf").side)
        assertEquals(false, trainingContext(subject, f, null, null).white)
    }

    @Test fun whitePackGivesWhiteContext() {
        assertEquals(true, trainingContext(subject, flow("bird"), null, null).white)
    }

    @Test fun contextSideAlwaysEqualsPackSide() {
        listOf("siciliana-najdorf", "bird", "italiana").forEach {
            val f = flow(it)
            assertEquals(pack(it).side == PackSide.WHITE, trainingContext(subject, f, null, null).white, it)
        }
    }
}

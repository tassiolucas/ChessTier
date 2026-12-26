package app.chesstier.training.session

import app.chesstier.navigation.Destination
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private fun stu(san: String, tag: String) = PackMove(san, "Porque $san ajuda.", "Plano.", listOf(tag), "Ele responde.")
private fun opp(san: String) = PackMove(san)

private val PACK = TrainingPack(
    1, "italiana", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Centro."), eco = "C50",
    lines = listOf(
        PackLine("principal", "Italiana", listOf(stu("e4", "centro"), opp("e5"), stu("Nf3", "centro"))),
        PackLine("pianissimo", "Pianissimo", listOf(stu("e4", "centro"), opp("e5"), stu("Nf3", "centro"), opp("Nc6"), stu("Bc4", "estrutura"), opp("Bc5"), stu("c3", "estrutura"))),
    ),
)

/** AC-ACA-27: the guided session trains the line the suggestion names, not only the first one of the pack. */
class TrainingLineChoiceTest {
    @Test fun `AC-ACA-27 the session trains the line asked by lineId`() {
        assertEquals(2, assertNotNull(TrainingSession.of(PACK)).moveCount)
        val variant = assertNotNull(TrainingSession.of(PACK, "pianissimo"))
        assertEquals("pianissimo", variant.lineId)
        assertEquals(4, variant.moveCount)
    }

    @Test fun `AC-ACA-27 the intro of a variant shows the variant's moves and concepts`() {
        val flow = TrainingFlow(PACK, assertNotNull(TrainingSession.of(PACK, "pianissimo")))
        val intro = assertIs<TrainingView.Intro>(flow.view())
        assertEquals(4, intro.moves)
        assertEquals(listOf("centro", "estrutura"), intro.tags)
    }

    @Test fun `AC-ACA-27 a variant without a text of its own has no why block, the main line keeps the pack's`() {
        val main = assertIs<TrainingView.Intro>(TrainingFlow(PACK, assertNotNull(TrainingSession.of(PACK))).view())
        assertEquals("Centro.", main.why)
        val variant = assertIs<TrainingView.Intro>(TrainingFlow(PACK, assertNotNull(TrainingSession.of(PACK, "pianissimo"))).view())
        assertNull(variant.why, "the main line's why is not the variant's")
        assertNull(variant.plan)
    }

    @Test fun `AC-ACA-27 a variant with a text of its own shows it`() {
        val own = PACK.copy(lines = PACK.lines.map { if (it.id == "pianissimo") it.copy(intro = PackIntro("Joga devagar.", "Preparar d3.")) else it })
        val variant = assertIs<TrainingView.Intro>(TrainingFlow(own, assertNotNull(TrainingSession.of(own, "pianissimo"))).view())
        assertEquals("Joga devagar.", variant.why)
        assertEquals("Preparar d3.", variant.plan)
    }

    @Test fun `AC-ACA-27 the heading of a variant shows its own first moves, not the main line's`() {
        val trap = PackLine("armadilha", "Armadilha", listOf(stu("e4", "centro"), opp("e5"), stu("Nf3", "centro"), opp("d6"), stu("Bc4", "centro")))
        assertEquals("1.e4 e5 2.Cf3 Cc6", TrainingHeading.moves("e4 e5 Nf3 Nc6 Bc4", 4))
        assertEquals("1.e4 e5 2.Cf3 d6 3.Bc4", TrainingHeading.line(trap))
        assertEquals("1.e4 e5 2.Cf3 Cc6 3.Bc4", TrainingHeading.line(PackLine("p", "P", listOf(stu("e4", "c"), opp("e5"), stu("Nf3", "c"), opp("Nc6"), stu("Bc4", "c")))))
    }

    @Test fun `AC-ACA-27 a saved lineId that the pack no longer has trains the main line, never another`() {
        assertEquals("pianissimo", PACK.trainableLine("pianissimo"))
        assertNull(PACK.trainableLine("removida"))
        assertNull(PACK.trainableLine("principal")) // the main line is the default
        assertNull(PACK.trainableLine(null))
    }

    @Test fun `AC-ACA-27 the opening training destination carries the line and keeps its old key`() {
        assertEquals("academy-opening-train:italiana", Destination.OpeningTrain("italiana").key)
        val variant = Destination.OpeningTrain("italiana", "pianissimo")
        assertEquals("academy-opening-train:italiana/pianissimo", variant.key)
        assertEquals(variant, Destination.fromKey(variant.key))
        assertEquals(Destination.OpeningTrain("italiana"), Destination.fromKey("academy-opening-train:italiana"))
    }
}

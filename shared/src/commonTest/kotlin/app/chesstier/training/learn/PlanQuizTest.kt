package app.chesstier.training.learn

import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun m(san: String, plan: String?, vararg tags: String) = PackMove(san, "Porque $san.", plan, tags.toList())
private fun pack(vararg lines: PackLine) = TrainingPack(1, "t", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("x"), lines.toList(), "C50")

/** AC-ACA-22: pergunta de 3 opções feita só de planos do pacote. */
class PlanQuizTest {
    private val pool = listOf("Plano B", "Plano C", "Plano D")

    @Test fun threeOptionsWithTheRightOneAtTheIndexAndTwoFromThePool() {
        val q = assertNotNull(PlanQuiz.of("Plano A", pool, seed = 7))
        assertEquals(3, q.options.size); assertEquals("Plano A", q.options[q.correct])
        assertEquals(2, q.options.count { it in pool }); assertEquals(3, q.options.toSet().size)
    }

    @Test fun sameSeedSameOrderAndSomeSeedMovesTheRightOne() {
        assertEquals(PlanQuiz.of("Plano A", pool, 3), PlanQuiz.of("Plano A", pool, 3))
        val positions = (0..30).map { PlanQuiz.of("Plano A", pool, it)!!.correct }.toSet()
        assertTrue(positions.size > 1, "a certa nao pode ficar sempre no mesmo lugar: $positions")
    }

    @Test fun poolEntriesEqualToTheRightPlanOrDuplicatedAreNeverWrongOptions() {
        val q = assertNotNull(PlanQuiz.of("Plano A", listOf("plano a ", "Plano B", "Plano B", "Plano C"), 1))
        assertEquals(setOf("Plano A", "Plano B", "Plano C"), q.options.toSet())
    }

    @Test fun withoutTwoDifferentWrongPlansThereIsNoQuiz() {
        assertNull(PlanQuiz.of("Plano A", listOf("Plano B"), 1))
        assertNull(PlanQuiz.of("Plano A", listOf("Plano A", "plano a"), 1))
        assertNull(PlanQuiz.of("Plano A", emptyList(), 1))
    }

    @Test fun labelIsThePlanOrTheTagsAndNothingElse() {
        assertEquals("Ocupar o centro", PlanQuiz.label("  Ocupar o centro ", listOf("centro")))
        assertEquals("Centro, desenvolvimento", PlanQuiz.label(null, listOf("centro", "desenvolvimento")))
        assertNull(PlanQuiz.label(" ", emptyList()))
    }

    @Test fun poolComesFromOtherLinesFirstAndNeverFromNowhere() {
        val p = pack(
            PackLine("a", "A", listOf(m("e4", "Plano A1"), PackMove("e5"), m("Nf3", "Plano A2"))),
            PackLine("b", "B", listOf(m("d4", "Plano B1"), PackMove("d5"), m("c4", null, "centro"))),
        )
        val pool = PlanQuiz.poolOf(p, "a")
        assertEquals(listOf("Plano B1", "Centro"), pool.take(2))
        assertTrue("Plano A2" in pool && "Plano A1" in pool)
        assertTrue(pool.all { it in setOf("Plano A1", "Plano A2", "Plano B1", "Centro") })
    }
}

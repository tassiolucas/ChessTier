package app.chesstier.training.session

import app.chesstier.training.learn.Chapters
import app.chesstier.training.learn.PlanQuiz
import app.chesstier.training.learn.WhyLine
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val root = File("../composeApp/src/commonMain/composeResources/files/training")
private val all: List<TrainingPack> = listOf("openings", "middlegame", "endgames").flatMap { track ->
    File(root, track).listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }.map { assertNotNull(TrainingPackReader.parse(it.readText()), it.name) }
}

/** Jogar antes de ler, com os pacotes de verdade (AC-ACA-21, AC-ACA-22, AC-ACA-23): nada inventado, tudo jogável até o fim. */
class ShippedLearnTest {
    /** AC-ACA-22: as opções são só planos (ou conceitos) do próprio pacote; a certa é a do lance. */
    @Test fun everyQuizOfEveryShippedPackUsesOnlyTextOfThePack() {
        var withQuiz = 0
        all.forEach { p ->
            val pool = PlanQuiz.poolOf(p, p.lines.first().id)
            val first = p.lines.first().moves.first { it.why != null }
            val right = PlanQuiz.label(first.plan, first.tags) ?: return@forEach
            val q = PlanQuiz.of(right, pool, seed = 1) ?: return@forEach
            withQuiz++
            assertEquals(right, q.options[q.correct], p.id)
            assertTrue(q.options.all { it == right || it in pool }, p.id)
        }
        assertTrue(withQuiz >= all.size * 9 / 10, "só $withQuiz de ${all.size} pacotes geram a pergunta")
    }

    /** AC-ACA-21: o porquê de cada lance cabe numa linha de até 90 caracteres, ou é cortado em palavra inteira com reticências. */
    @Test fun everyWhyFitsOneLineOrIsCutAtAWholeWord() {
        all.flatMap { p -> p.lines.flatMap { l -> l.moves.mapNotNull { it.why } } }.forEach { why ->
            val line = WhyLine.of(why)
            assertTrue(line.text.length <= WhyLine.MAX, line.text)
            if (line.truncated) assertTrue(why.startsWith(line.text.removeSuffix("…")), why)
            else assertEquals(why.trim(), line.text)
        }
    }

    /** AC-ACA-23: cada capítulo de cada abertura dos pacotes treina até o fim, com 1 a 3 estrelas. */
    @Test fun everyChapterOfEveryShippedOpeningPlaysToTheEnd() {
        all.forEach { p ->
            val total = assertNotNull(TrainingSession.of(p), p.id).moveCount
            Chapters.of(total).forEach { c ->
                val flow = TrainingFlow(p, assertNotNull(TrainingSession.of(p, chapter = c), "${p.id} cap ${c.number}"))
                assertEquals(c.count, flow.view().let { assertIs<TrainingView.Intro>(it).moves }, p.id)
                flow.start()
                var guard = 0
                while (flow.stage != TrainingStage.DONE && guard++ < 2_000) {
                    while (flow.settling != null) flow.settled()
                    val m = checkNotNull(flowLineMove(flow)) { "${p.id} cap ${c.number}: sem lance" }
                    assertIs<TrainingAnswer.Right>(flow.play(m.from, m.to, m.promotion), "${p.id} cap ${c.number}")
                }
                while (flow.settling != null) flow.settled()
                assertEquals(TrainingStage.DONE, flow.stage, "${p.id} cap ${c.number}")
                assertTrue(flow.stars in 1..3)
            }
        }
    }

    private fun flowLineMove(flow: TrainingFlow) = TrainingFlow::class.java.getDeclaredField("session").apply { isAccessible = true }
        .get(flow).let { (it as TrainingSession).lineMove }
}

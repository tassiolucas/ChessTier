package app.chesstier.training

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.training.LessonDone
import app.chesstier.ui.training.LessonDrillContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Lesson executor screenshots (Raffi lesson 3, position 2 of 7), day and night, and the strings it points to. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class LessonScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val raffi = Roster.byId("raffi")!!

    private fun step() = assertIs<LessonStep.Drill>(
        LessonRun.step(raffi, FloorProgress.Training(2), LessonPositions(mapOf("raffi_3" to 1)), "raffi_3"),
    )

    private fun shoot(name: String, night: Boolean, content: @androidx.compose.runtime.Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (846 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        val bytes = try {
            var image = scene.render(0)
            for (frame in 1..30) {
                Thread.sleep(50)
                image.close()
                image = scene.render(frame * 50_000_000L)
            }
            (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes.also { image.close() }
        } finally {
            scene.close()
        }
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    private fun drillShot(name: String, night: Boolean, drill: (PositionDrill) -> PositionDrill = { it }): ByteArray {
        val step = step()
        return shoot(name, night) {
            LessonDrillContent(raffi.name, step, drill(step.drill), { _, _, _ -> }, {}, {})
        }
    }

    @Test
    fun positionInDayAndNight() {
        val day = drillShot("lesson-day", night = false)
        val night = drillShot("lesson-night", night = true)
        assertTrue(day.isNotEmpty() && night.isNotEmpty())
        assertFalse(day.contentEquals(night))
    }

    @Test
    fun feedbackChangesTheScreen() {
        val fresh = drillShot("lesson-fresh", night = false)
        val answer = step().drill.position.answers.first()
        val wrongTwice = drillShot("lesson-hint", night = false) { it.attempt("e1", "e2").attempt("e1", "d2") }
        val solved = drillShot("lesson-solved", night = false) { it.attempt(answer.from, answer.to, answer.promotion) }
        assertFalse(fresh.contentEquals(wrongTwice))
        assertFalse(fresh.contentEquals(solved))
        assertFalse(wrongTwice.contentEquals(solved))
    }

    @Test
    fun doneScreenDiffersWhenTheChallengeOpens() {
        val more = shoot("lesson-done", night = false) { LessonDone(raffi.name, challengeOpen = false, onBack = {}) }
        val open = shoot("lesson-done-challenge", night = false) { LessonDone(raffi.name, challengeOpen = true, onBack = {}) }
        assertFalse(more.contentEquals(open))
    }

    @Test
    fun everyPositionsLessonHasItsPromptAndTheExecutorStrings() {
        val prompts = listOf("sarah", "raffi").flatMap { id ->
            LessonCatalog.forOpponent(id)!!.filter { it.kind is LessonKind.Positions }.map { it.promptKey }
        }
        prompts.forEach { assertNotNull(Res.allStringResources[it], "missing string resource $it") }
        listOf(
            "lesson_position_counter", "lesson_correct", "lesson_wrong", "lesson_hint", "lesson_next", "lesson_finish",
            "lesson_done_title", "lesson_done_challenge_open", "lesson_done_more", "lesson_back_to_training", "lesson_unavailable",
        ).forEach { assertNotNull(Res.allStringResources[it], "missing string resource $it") }
    }
}

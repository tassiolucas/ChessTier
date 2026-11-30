package app.chesstier.lessons

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.intro.IntroTimeline
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.intro.IntroFrame
import app.chesstier.ui.lessons.ExamRow
import app.chesstier.ui.lessons.LessonsContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Lessons list and exam of floors 2-12 (all tutors but Sarah), day and night (#290-#300). Runs in the regression workflow. */
class LessonsListScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val tutors = TutorLessons.all.filter { it.tutorId != "sarah" }.associateBy { it.tutorId }

    private fun shoot(name: String, night: Boolean, content: @Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        var image = scene.render(0)
        for (f in 1..30) { Thread.sleep(50); image.close(); image = scene.render(f * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test fun lessonsListInDayAndNight() {
        for ((id, trail) in tutors) {
            val progress = LessonProgress(completed = 4)
            val day = shoot("lessons-list-$id-day", false) { LessonsContent(trail, progress, {}, {}) }
            val night = shoot("lessons-list-$id-night", true) { LessonsContent(trail, progress, {}, {}) }
            assertFalse(day.contentEquals(night), "$id: day and night must differ")
        }
    }

    @Test fun examRowLockedAndUnlockedInDayAndNight() {
        for ((id, _) in tutors) {
            val t = checkNotNull(Roster.byId(id))
            for (night in listOf(false, true)) {
                val tag = if (night) "night" else "day"
                val locked = shoot("exam-row-$id-locked-$tag", night) { ExamRow(app.chesstier.lessons.challengeCardTitle(t), t.name, t.eloMin, t.eloMax, false, {}) }
                val open = shoot("exam-row-$id-open-$tag", night) { ExamRow(app.chesstier.lessons.challengeCardTitle(t), t.name, t.eloMin, t.eloMax, true, {}) }
                assertFalse(locked.contentEquals(open), "$id $tag: unlocked exam must differ")
            }
        }
    }

    @Test fun sarahChallengeCardInDayAndNight() {
        val t = checkNotNull(Roster.byId("sarah"))
        val title = app.chesstier.lessons.challengeCardTitle(t)
        assertTrue(title.startsWith("Desafio"), "Sarah's card must read 'Desafio...': $title")
        for (night in listOf(false, true)) {
            val tag = if (night) "night" else "day"
            val locked = shoot("exam-row-sarah-locked-$tag", night) { ExamRow(title, t.name, t.eloMin, t.eloMax, false, {}) }
            val open = shoot("exam-row-sarah-open-$tag", night) { ExamRow(title, t.name, t.eloMin, t.eloMax, true, {}) }
            assertFalse(locked.contentEquals(open), "sarah $tag: unlocked exam must differ")
        }
    }

    @Test fun examIntroInDayAndNight() {
        for (id in tutors.keys) {
            val t = checkNotNull(Roster.byId(id))
            val day = shoot("exam-intro-$id-day", false) { IntroFrame(t, IntroTimeline().stateAt(4000), false, {}) }
            val night = shoot("exam-intro-$id-night", true) { IntroFrame(t, IntroTimeline().stateAt(4000), false, {}) }
            assertFalse(day.contentEquals(night), "$id: day and night must differ")
        }
    }
}

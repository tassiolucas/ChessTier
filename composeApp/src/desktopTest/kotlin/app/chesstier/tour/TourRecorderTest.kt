package app.chesstier.tour

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class TourRecorderTest {
    private fun recorder(strict: Boolean) =
        TourRecorder(kotlin.io.path.createTempDirectory("tour").toFile(), strict) { it.writeText("png") }

    @Test
    fun failedStepIsNamedAndStillCaptured() {
        val rec = recorder(strict = false)
        val aborted = assertFailsWith<LegAborted> { rec.step("menu-hint", "Hint") { error("boom") } }
        assertEquals("menu-hint", aborted.step.slug)
        assertTrue(File(rec.dir, "01-menu-hint.png").exists())
        val failure = assertFailsWith<IllegalStateException> { rec.assertNoFailures() }
        assertTrue("menu-hint" in failure.message.orEmpty() && "boom" in failure.message.orEmpty())
    }

    @Test
    fun knownDefectDoesNotFailUnlessStrict() {
        val tolerant = recorder(strict = false)
        assertFailsWith<LegAborted> { tolerant.step("new-white", "New", knownDefect = "#151") { error("crash") } }
        assertEquals(StepStatus.KNOWN_DEFECT, tolerant.steps.single().status)
        tolerant.assertNoFailures()

        val strict = recorder(strict = true)
        assertFailsWith<LegAborted> { strict.step("new-white", "New", knownDefect = "#151") { error("crash") } }
        assertFailsWith<IllegalStateException> { strict.assertNoFailures() }
    }

    @Test
    fun fixedDefectTurnsOk() {
        val rec = recorder(strict = false)
        rec.step("new-white", "New", knownDefect = "#151") { }
        assertEquals(StepStatus.OK, rec.steps.single().status)
    }

    @Test
    fun galleryPairsDayAndNightByStepNumber() {
        val root = kotlin.io.path.createTempDirectory("gallery").toFile()
        for (mode in listOf("day", "night")) {
            val rec = TourRecorder(File(root, mode), false) { it.writeText("png") }
            rec.step("home", "Home") { }
            rec.save()
        }
        TourGallery.write(root, "tempo 1s")
        val html = File(root, "index.html").readText()
        assertTrue("day/01-home.png" in html && "night/01-home.png" in html && "tempo 1s" in html)
    }
}

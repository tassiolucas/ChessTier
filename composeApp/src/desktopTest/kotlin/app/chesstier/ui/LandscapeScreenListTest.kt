package app.chesstier.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-LAY-01: cada tela da lista de paisagem é verificada por exatamente uma classe de área (nada se perde na divisão). */
class LandscapeScreenListTest : LandscapeScreenshotSupport() {
    @Test
    fun everyScreenBelongsToExactlyOneAreaClass() {
        val covered = LandscapeMatchScreenshotTest.SCREENS + LandscapeLessonsScreenshotTest.SCREENS + LandscapeAcademyScreenshotTest.SCREENS + LandscapeTabsScreenshotTest.SCREENS + LandscapeChallengeScreenshotTest.SCREENS
        assertEquals(allScreenNames().sorted(), covered.sorted())
    }
}

package app.chesstier.lessons

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** #844 (AC-TUT-12): o filme de apresentação é só da Sarah; o banner do Raffi (e dos outros) não oferece "Rever apresentação". */
class IntroFilmTest {
    @Test fun `AC-TUT-12 only Sarah has the presentation film`() {
        assertTrue(hasIntroFilm("sarah"))
        assertFalse(hasIntroFilm("raffi"))
        assertEquals(listOf("sarah"), Roster.all.map { it.id }.filter(::hasIntroFilm))
    }
}

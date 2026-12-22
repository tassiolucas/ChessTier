package app.chesstier.engagement

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AC-TRE-28 (#969), sobre o passo "Lição do andar" do AC-TRE-19: abre a próxima lição, não a lista (o onboarding vem antes: AC-AUL-46). */
class FloorStepTargetTest {
    @Test fun `AC-TRE-28 a lesson ref opens that lesson straight away`() {
        assertEquals(4, floorStepLesson("lesson:2:4"))
        assertEquals(1, floorStepLesson("lesson:1:1"))
    }

    @Test fun `AC-TRE-28 the exam keeps the tutor entry`() = assertNull(floorStepLesson("challenge:2"))

    @Test fun `AC-TRE-28 a malformed ref opens the entry`() {
        assertNull(floorStepLesson("lesson:2"))
        assertNull(floorStepLesson("lesson:2:x"))
    }
}

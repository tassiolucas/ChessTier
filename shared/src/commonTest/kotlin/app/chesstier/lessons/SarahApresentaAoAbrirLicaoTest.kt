package app.chesstier.lessons

import kotlin.test.Test
import kotlin.test.assertNull

/** AC-TUT-12: a apresentação da Sarah só existe no banner do submapa; abrir lição (openStop) nunca a mostra de novo. */
class SarahApresentaAoAbrirLicaoTest {
    private val sarah = TutorLessons.SARAH

    @Test
    fun `AC-TUT-12 pular os Primeiros passos e abrir a licao 1 duas vezes nao apresenta a Sarah`() {
        val pulou = checkNotNull(LessonProgress().completeFirstSteps()) // "Já sei jogar"
        repeat(2) { vez -> assertNull(pulou.presentationBeforeStop(sarah), "openStop da lição 1, ${vez + 1}ª abertura") }
    }

    @Test
    fun `AC-TUT-12 abrir qualquer licao nunca apresenta a Sarah`() {
        for (done in 0 until TutorLessons.STOPS) {
            assertNull(LessonProgress(completed = done).presentationBeforeStop(sarah), "lição ${done + 1}")
        }
    }
}

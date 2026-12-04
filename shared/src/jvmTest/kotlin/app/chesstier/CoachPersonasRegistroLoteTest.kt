package app.chesstier

import app.chesstier.coach.CoachPersonas
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/**
 * Lote de tutores (#583): o registro comum reúne os tutores dos andares 4 a 12 na ordem dos andares, sem perder
 * Raffi e Carol nem duplicar entrada. Roberto (andar 4, #848) entra com o lote #867 e ganha a vaga entre Carol e Lygia.
 * Rastreio: AC-VOZ-16 (tutor só com texto até ser apresentado), cada tutor resolvido por id em [CoachPersonas.byId].
 */
class CoachPersonasRegistroLoteTest {
    private val ordemDosAndares = listOf("sarah", "raffi", "carol", "roberto", "lygia", "vitor", "kamila", "laura", "thiele", "igor", "raphael", "fabiano")

    @Test
    fun registroTemTodosOsTutoresNaOrdemDosAndares() {
        assertEquals(ordemDosAndares, CoachPersonas.tutors.map { it.id })
    }

    @Test
    fun cadaTutorResolvePeloProprioId() {
        CoachPersonas.tutors.forEach { assertSame(it, CoachPersonas.byId(it.id)) }
    }
}

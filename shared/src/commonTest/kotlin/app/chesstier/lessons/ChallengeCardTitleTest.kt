package app.chesstier.lessons

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals

class ChallengeCardTitleTest {
    @Test
    fun `the last card is the tutor's challenge with the right article`() {
        assertEquals("Desafio da Sarah", challengeCardTitle(checkNotNull(Roster.byId("sarah"))))
        assertEquals("Desafio do Raffi", challengeCardTitle(checkNotNull(Roster.byId("raffi"))))
    }

    @Test
    fun `every floor gets one title that never says prova`() {
        val titles = Roster.all.map(::challengeCardTitle)
        assertEquals(12, titles.toSet().size)
        titles.forEach { assertEquals(true, it.startsWith("Desafio d") && !it.contains("rova", ignoreCase = true), it) }
    }
}

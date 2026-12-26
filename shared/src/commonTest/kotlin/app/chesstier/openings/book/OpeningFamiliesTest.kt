package app.chesstier.openings.book

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AC-ACA-27: a game the book names only by its catalog (another move order, or short of the end of a line) still belongs to the ficha of that family. */
class OpeningFamiliesTest {
    private val families = OpeningFamilies(
        mapOf(
            "london" to "Sistema London", "espanhola" to "Abertura Espanhola (Ruy Lopez)", "italiana" to "Abertura Italiana (Giuoco Piano)",
            "indiana-rei" to "Defesa Índia do Rei", "indiana" to "Defesa Índia do Rei: Sistema Saemisch", "outra-a" to "Gambito Tal", "outra-b" to "Gambito Tal",
        ),
    )

    @Test fun `a catalog name that carries the name of the ficha belongs to it`() {
        assertEquals("london", families.match("Abertura do Peão da Dama, Sistema London Acelerado"))
        assertEquals("london", families.match("Defesa Indiana, Sistema London Acelerado"))
        assertEquals("espanhola", families.match("Ruy Lopez, Defesa Morphy"))
        assertEquals("espanhola", families.match("Abertura Espanhola: Berlinense"))
        assertEquals("italiana", families.match("Giuoco Piano, Variante Principal"))
    }

    @Test fun `a general name belongs to no ficha`() {
        assertNull(families.match("Abertura do Peão da Dama, Variante Zukertort"))
        assertNull(families.match("Abertura do Rei Cavalo, Variante Normal"))
        assertNull(families.match(""))
    }

    @Test fun `the longest name wins, accents and case do not matter`() {
        assertEquals("indiana", families.match("DEFESA INDIA DO REI: sistema saemisch, linha principal"))
        assertEquals("indiana-rei", families.match("Defesa Índia do Rei, Ataque dos Quatro Peões"))
    }

    @Test fun `two fichas that tie on the name match nothing`() {
        assertNull(families.match("Gambito Tal, Aceito"))
    }

    @Test fun `a catalog name listed whole matches only that whole name`() {
        val withNames = OpeningFamilies(
            mapOf("nimzo" to "Defesa Nimzo-Índia"),
            mapOf("nimzo" to listOf("Defesa Nimzo-Indiana"), "rubinstein" to listOf("Defesa Nimzo-Indiana, Sistema Rubinstein"), "gemeo-a" to listOf("Nome Igual"), "gemeo-b" to listOf("Nome Igual")),
        )
        assertEquals("nimzo", withNames.match("Defesa Nimzo-Indiana"))
        assertEquals("rubinstein", withNames.match("defesa NIMZO-INDIANA, sistema rubinstein"))
        assertNull(withNames.match("Defesa Nimzo-Indiana, Variante Normal"), "a longer name is another position")
        assertNull(withNames.match("Defesa Nimzo-Indiana, Sistema Rubinstein, Linha Principal"))
        assertNull(withNames.match("Nome Igual"), "two packs on the same whole name match nothing")
    }

    @Test fun `a name is found as whole words only`() {
        assertNull(families.match("Sistema Londonesco"))
        assertEquals("london", families.match("o sistema london."))
    }

    @Test fun `move labels and very short words are not names`() {
        assertEquals(listOf("abertura larsen"), OpeningFamilies.coresOf("Abertura Larsen (1.b3)"))
        assertEquals(listOf("abertura espanhola", "ruy lopez"), OpeningFamilies.coresOf("Abertura Espanhola (Ruy Lopez)"))
        assertEquals(emptyList(), OpeningFamilies.coresOf("Bird (1.f4)"))
    }
}

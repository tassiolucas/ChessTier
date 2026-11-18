package app.chesstier.training.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PackVoiceTest {
    @Test fun flagsFirstPersonAndCharacterWords() {
        listOf(
            "Eu jogo Cf3 aqui.", "Isso me ajuda.", "Venha comigo.", "Sarah explica.",
            "O meu bispo fica forte.", "Minha dama sai cedo.", "Meus peões avançam.", "Minhas peças se ativam.",
            "Nós trocamos as damas.", "NÓS ganhamos tempo.", "O nosso plano é simples.", "A nossa torre domina.",
            "Nossos peões ficam firmes.", "Nossas peças cooperam.", "Agora vou roque.", "Vamos jogar d4.",
        ).forEach { assertTrue(PackVoice.violations(it).isNotEmpty(), "should flag: $it") }
    }

    @Test fun neutralVoiceIsNotFlagged() {
        listOf(
            "O bispo ocupa a diagonal e pressiona o centro.", "Troque as damas para simplificar.",
            "Isso nos dá espaço.", // "nos" (no accent) is an object pronoun, not the banned subject "nós"
            "A dama preta vai para h4.", "Vale a pena avançar o peão.", "O plano é jogar d4 e abrir o centro.",
            "Os dois cavalos defendem o centro.", "O vaivém das damas termina em empate.",
            "Cavalo em f3 controla e5 (Vouga não é peça).", // "Vouga" contains "vou" but is a different word
        ).forEach { assertEquals(emptyList(), PackVoice.violations(it), "should pass: $it") }
    }

    @Test fun matchesWholeWordsOnly() {
        assertFalse(PackVoice.FIRST_PERSON.containsMatchIn("Vouga"))
        assertFalse(PackVoice.FIRST_PERSON.containsMatchIn("seminário")) // contains "min", "me" inside
        assertTrue(PackVoice.FIRST_PERSON.containsMatchIn("(nosso plano)"))
    }
}

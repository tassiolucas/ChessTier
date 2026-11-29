package app.chesstier.sim

import app.chesstier.game.PlayerColor
import kotlin.test.Test

/** Redator por templates da #6 no app real: toda fala do diretor vira frase, sem repetir em 10 falas, sem rede. */
class CenariosRedatorTest {
    /** Møller (Giuoco Piano), 13 lances de cada lado. */
    private val brancas = listOf("e2e4", "g1f3", "f1c4", "c2c3", "d2d4", "c3d4", "b1c3", "e1g1", "d4d5", "f1e1", "e1e4", "c1g5", "f3g5")
    private val pretas = listOf("e7e5", "b8c6", "f8c5", "g8f6", "e5d4", "c5b4", "f6e4", "b4c3", "c3f6", "c6e7", "d7d6", "f6g5", "h7h6")

    @Test
    fun partidaLongaComFrasesVariadas() = simular("redator-partida-longa", oponente = pretas, momentoDeEnsino = true) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        brancas.forEachIndexed { i, uci ->
            tocar(uci)
            esperar("lance ${i + 1} e a resposta") { lances.size == 2 * (i + 1) }
            esperar("análise do lance ${i + 1}", timeoutMs = 15_000) { analises.size >= 2 * i + 1 }
        }
        esperar("todas as análises", timeoutMs = 20_000) { analises.size == lances.size }
        pausa(500)
        // O feed é mais novo primeiro; as falas do coach na ordem em que saíram.
        val feed = facade.coachFeed.value.reversed()
        // A apresentação ("Prazer em te conhecer") não vem do redator: é dita uma vez por tutor (#438) e o texto é o
        // mesmo para todos. O cenário abre o app com o tutor padrão e troca de coach antes da partida, então a
        // apresentação sai duas vezes na mesma janela por construção; a variedade medida aqui é a do redator.
        // Com a Sarah em cena (AC-VOZ-07, #690) a apresentação do catálogo é "Muito prazer. Pode começar...".
        val apresentacoes = listOf("Prazer em te conhecer", "Muito prazer")
        val repetidas = feed.windowed(10, partialWindows = true).flatMap { janela ->
            janela.filterNot { f -> apresentacoes.any(f::startsWith) }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        }.toSet()
        nota("falas repetidas numa janela de 10: $repetidas")
        conferir("nenhuma frase se repete numa janela de 10 falas") { repetidas.isEmpty() }
        val deLance = falas.filter { it.insight != null }
        // Spec #561 (seção 3.6): alvo de 20% a 30% dos meios-lances com fala (antes ~70%); 35% de folga no teto.
        nota("falas de lance: ${deLance.size} em ${lances.size} meios-lances")
        conferir("o diretor falou ao longo da partida, no ritmo da spec (20% a 35% dos meios-lances)") {
            deLance.size in (lances.size * 20 / 100)..(lances.size * 35 / 100)
        }
        conferir("nenhuma fala caiu no texto genérico de reserva") { feed.none { it.isBlank() } }
        print("feed-da-partida-longa")
    }
}

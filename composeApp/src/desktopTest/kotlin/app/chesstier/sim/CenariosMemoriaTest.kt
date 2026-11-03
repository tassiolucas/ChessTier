package app.chesstier.sim

import app.chesstier.coach.director.Intent
import app.chesstier.game.PlayerColor
import kotlin.test.Test

/**
 * Memória do coach da #12 com partidas seguidas em que a dama sai cedo (mate do pastor).
 * Depois de duas, o erro vira recorrente; depois de três, a partida seguinte começa com o foco da sessão.
 */
class CenariosMemoriaTest {
    private val pastorPretas = listOf("e7e5", "b8c6", "g8f6")

    private suspend fun Simulacao.mateDoPastor(partida: Int) {
        novaPartida(PlayerColor.WHITE)
        esperar("partida $partida começa") { partidaAtiva && lances.isEmpty() }
        tocar("e2e4")
        esperar("e5") { lances.size == 2 }
        tocar("d1h5")
        esperar("Cc6") { lances.size == 4 }
        tocar("f1c4")
        esperar("Cf6??") { lances.size == 6 }
        tocar("h5f7")
        esperar("mate do pastor (partida $partida)") { facade.gameOver.value?.result == "1-0" }
        esperar("partida $partida gravada", timeoutMs = 15_000) { facade.recentGames.value.size == partida }
        nota("recorrentes depois da partida $partida: ${facade.profile.value.recurringMistakes}")
    }

    @Test
    fun focoDaSessaoDepoisDeTresPartidas() = simular(
        "memoria-foco-da-sessao",
        oponente = List(4) { pastorPretas }.flatten(),
    ) {
        abrirJogar()
        mateDoPastor(1)
        mateDoPastor(2)
        conferir("depois de duas, a dama cedo é erro recorrente") { "early_queen" in facade.profile.value.recurringMistakes }
        mateDoPastor(3)
        val antes = falas.size
        novaPartida(PlayerColor.WHITE)
        esperar("a 4ª partida começa") { partidaAtiva && lances.isEmpty() }
        esperar("anuncia o foco da sessão: dama cedo") {
            falas.drop(antes).any { it.intent == Intent.SESSION_FOCUS && it.focus?.concept?.id == "early_queen" }
        }
        print("foco-da-sessao")
    }

    @Test
    fun erroRecorrenteLembradoNoLance() = simular(
        "memoria-recorrente-no-lance",
        oponente = List(3) { pastorPretas }.flatten(),
        defeitoConhecido = "#45",
    ) {
        abrirJogar()
        mateDoPastor(1)
        mateDoPastor(2)
        val antes = falas.size
        novaPartida(PlayerColor.WHITE)
        esperar("a 3ª partida começa") { partidaAtiva && lances.isEmpty() }
        tocar("e2e4")
        esperar("e5") { lances.size == 2 }
        tocar("d1h5")
        esperar("a Lia lembra do erro recorrente na Dh5", timeoutMs = 10_000) {
            falas.drop(antes).count { it.intent == Intent.RECURRING_MISTAKE } == 1
        }
    }
}

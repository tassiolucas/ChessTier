package app.chesstier.sim

import app.chesstier.game.PlayerColor
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.Tier
import kotlin.test.Test

/**
 * Árvore de conhecimentos da #11 em três partidas reais (mate do pastor): mate e peça solta usados bem em 3 partidas
 * diferentes viram domínio e sobem o tier; "não perder tempo" não, porque a dama saiu cedo em todas.
 */
class CenariosConhecimentoTest {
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
        val livro = facade.knowledge.value
        nota("depois da partida $partida: " + listOf("xeque-e-mate", "pecas-soltas", "desenvolvimento", "tempo")
            .joinToString { "$it=${livro.state(it)} (${livro.of(it).gamesUsed} partidas)" } + " · tier ${Tier.of(livro)}")
    }

    @Test
    fun tresPartidasDominamMateEPecaSolta() = simular(
        "conhecimento-tres-partidas",
        oponente = List(3) { pastorPretas }.flatten(),
    ) {
        abrirJogar()
        mateDoPastor(1)
        conferir("uma partida só não domina nada, por mais que o conceito apareça") {
            facade.knowledge.value.state("xeque-e-mate") != KnowledgeState.MASTERED
        }
        mateDoPastor(2)
        conferir("duas partidas ainda não dominam") { facade.knowledge.value.state("xeque-e-mate") != KnowledgeState.MASTERED }
        mateDoPastor(3)
        conferir("mate dominado na 3ª partida") { facade.knowledge.value.state("xeque-e-mate") == KnowledgeState.MASTERED }
        conferir("peça solta dominada") { facade.knowledge.value.state("pecas-soltas") == KnowledgeState.MASTERED }
        conferir("\"não perder tempo\" não: a dama saiu cedo em todas") {
            facade.knowledge.value.state("tempo") != KnowledgeState.MASTERED
        }
        esperar("tier sobe para Cavalo e é comemorado") { facade.tierUp.value == Tier.KNIGHT }
        print("tier-cavalo")
    }
}

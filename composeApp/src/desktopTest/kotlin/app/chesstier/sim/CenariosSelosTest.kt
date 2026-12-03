package app.chesstier.sim

import app.chesstier.game.PlayerColor
import kotlin.test.Test

/** Selos de conceito da #10 na partida real: peça solta capturada, primeira vez × comum (limitado a 1 a cada 3 lances), nada para o oponente nem para erro. */
class CenariosSelosTest {
    private companion object {
        /** Os selos saem da análise assíncrona do lance; no regressivo (runners disputando o mesmo host) a partida roda ~6x mais lenta, e 15 s estourava (shard 4, run 47167573082). */
        const val ESPERA_SELO_MS = 60_000L
    }

    private suspend fun Simulacao.capturaADamaSolta() {
        novaPartida(PlayerColor.WHITE)
        esperar("partida começa") { partidaAtiva && lances.isEmpty() }
        tocar("e2e4")
        esperar("e5") { lances.size == 2 }
        tocar("g1f3")
        esperar("Dg5?? deixa a dama solta") { lances.size == 4 }
        tocar("f3g5")
        esperar("Cxg5") { lances.size >= 5 }
    }

    @Test
    fun seloDePecaSoltaPrimeiraVezEDepoisComum() = simular(
        "selos-peca-solta",
        oponente = listOf("e7e5", "d8g5", "a7a6") + listOf("e7e5", "d8g5", "a7a6"),
    ) {
        abrirJogar()
        capturaADamaSolta()
        esperar("selo de peça solta em g5, primeira vez", timeoutMs = ESPERA_SELO_MS) {
            selos.any { it.conceptId == "captures_hanging" && it.square == "g5" && it.firstTime && it.ply == 5 }
        }
        print("selo-primeira-vez")
        conferir("nenhum selo em lance do oponente") { selos.none { it.ply % 2 == 0 } }
        val antes = selos.size
        capturaADamaSolta()
        esperar("na segunda partida, só selos sem 'primeira vez'", timeoutMs = ESPERA_SELO_MS) {
            selos.size > antes && selos.drop(antes).none { it.firstTime }
        }
        pausa(300)
        conferir("limite de selo comum: o de g5 (ply 5) fica a menos de 3 lances do último comum") {
            selos.drop(antes).none { it.conceptId == "captures_hanging" && it.ply == 5 }
        }
    }

    @Test
    fun semSeloParaLanceRuim() = simular(
        "selos-nada-para-erro",
        oponente = listOf("e7e6", "a7a6", "h8h7"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("e2e3")
        esperar("e6") { lances.size == 2 }
        tocar("d1h5")
        esperar("a6") { lances.size == 4 }
        tocar("h5h7")
        esperar("Txh7") { lances.size == 6 }
        esperar("análises", timeoutMs = ESPERA_SELO_MS) { analises.size == 6 }
        pausa(300)
        conferir("Dxh7?? (captura de peão defendido) não ganha selo") { selos.none { it.ply == 5 } }
        conferir("nenhum selo para o oponente") { selos.none { it.ply % 2 == 0 } }
    }
}

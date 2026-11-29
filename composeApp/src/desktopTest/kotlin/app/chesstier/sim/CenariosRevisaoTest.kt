package app.chesstier.sim

import app.chesstier.game.PlayerColor
import kotlin.test.Test

/** Revisão pós-partida da #17: resumo cita o lance decisivo, navegação pelos momentos e partida antiga revista. */
class CenariosRevisaoTest {

    @Test
    fun revisaoDoMateDoLouco() = simular(
        "revisao-mate-do-louco",
        oponente = listOf("e7e5", "d8h4"),
    ) {
        abrirJogar()
        novaPartida(PlayerColor.WHITE)
        tocar("f2f3")
        esperar("e5") { lances.size == 2 }
        tocar("g2g4")
        esperar("mate") { facade.gameOver.value?.result == "0-1" }
        esperar("revisão pronta", timeoutMs = 15_000) { facade.lastReview.value != null }
        val revisao = facade.lastReview.value!!
        nota("resumo: ${revisao.summary}")
        nota("momentos: ${revisao.moments.joinToString { "${it.label} ${it.quality}" }}")
        conferir("o lance decisivo (g4??) está entre os momentos-chave") { revisao.moments.any { it.san == "g4" && it.byPlayer } }
        // AC-REV-01/AC-VOZ-08 (#690): o resumo é do catálogo da Sarah ("A partida mudou num lance seu"), sem a casa; o g4 está nos momentos-chave (acima).
        conferir("o resumo diz que a partida mudou num lance do jogador") { "num lance seu" in revisao.summary }
        conferir("o resumo não traz número de lance nem símbolos") {
            // O número do lance ("2. g4"); a casa no fim da frase ("para g4.") não conta.
            !Regex("""(?<![a-h])\d+\.|[+#]|\?\?""").containsMatchIn(revisao.summary)
        }
        conferir("a revisão numera o g4 como 2. g4 (o diretor e a linha do tempo usam o mesmo formatador)") {
            revisao.moments.first { it.san == "g4" }.label == "2. g4"
        }
        esperar("análise do g4 na linha do tempo") { analises.any { it.san == "g4" } }
        conferir("a linha do tempo (summary da análise) numera o g4 como 2. g4, igual à revisão") {
            analises.first { it.san == "g4" }.summary().startsWith("2. g4 ")
        }
        conferir("nenhuma fala do diretor sobre g4 usa outra numeração") {
            falas.mapNotNull { it.insight }.filter { it.san == "g4" }
                .all { app.chesstier.chess.MoveNotation.label(it.ply, it.san) == "2. g4" }
        }
        print("fim-com-resumo")
        conferir("abre a revisão") { facade.openReview() }
        esperar("revisão no primeiro momento") { facade.review.value?.index == 0 }
        print("revisao-momento-1")
        if (revisao.moments.size > 1) {
            facade.reviewStep(+1)
            esperar("avança para o próximo momento") { facade.review.value?.index == 1 }
            facade.reviewStep(-1)
            esperar("volta") { facade.review.value?.index == 0 }
        }
        facade.closeReview()
        esperar("fecha a revisão") { facade.review.value == null }

        val antiga = facade.recentGames.value.first()
        conferir("a partida do histórico também abre a revisão") { facade.openReview(antiga) }
        esperar("revisão da partida antiga") { facade.review.value?.review?.moments?.any { it.san == "g4" } == true }
        print("revisao-do-historico")
    }
}

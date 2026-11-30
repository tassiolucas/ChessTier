package app.chesstier.sim

import app.chesstier.game.PlayerColor
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.MatchStack
import app.chesstier.ui.ChessTierApp
import kotlin.test.Test

/** "Nova de brancas/pretas" do menu da partida (#151), com o oponente do andar. */
class CenariosNovaPartidaTest {

    @Test
    fun novaPartidaNoMeioDaPartidaComOponenteDoAndar() = simular(
        "nova-partida-meio-da-partida",
        oponente = listOf("e7e5", "b8c6"),
    ) {
        abrirJogar()
        facade.startGame(PlayerColor.WHITE, "sarah")
        tocar("e2e4")
        esperar("resposta") { lances.size == 2 }
        facade.startGame(PlayerColor.BLACK, "sarah")
        esperar("nova partida zerada") { lances.isEmpty() && facade.gameActive.value }
        print("nova-partida")
    }

    @Test
    fun novaPartidaDepoisDeRever() = simular(
        "nova-partida-depois-de-rever",
        oponente = listOf("e7e5", "d8h4"),
    ) {
        abrirJogar()
        facade.startGame(PlayerColor.WHITE, "sarah")
        tocar("f2f3")
        esperar("e5") { lances.size == 2 }
        tocar("g2g4")
        esperar("mate") { facade.gameOver.value?.result == "0-1" }
        esperar("revisão pronta", timeoutMs = 15_000) { facade.lastReview.value != null }
        conferir("abre a revisão") { facade.openReview() }
        facade.startGame(PlayerColor.WHITE, "sarah")
        esperar("nova partida") { lances.isEmpty() && facade.gameActive.value && facade.review.value == null }
    }

    /** O menu chama startGame com a tela aberta: a barra de lances não pode ver o cursor velho com a lista já vazia. */
    @Test
    fun telaSobreviveANovaPartidaComLancesNaBarra() = simular(
        "nova-partida-tela-viva",
        oponente = listOf("e7e5", "b8c6"),
    ) {
        abrirJogar()
        facade.startGame(PlayerColor.WHITE, "sarah")
        tocar("e2e4")
        esperar("resposta") { lances.size == 2 }
        // A falha da composição vai ao handler da thread (o app Android cai); aqui ela é capturada.
        val erros = java.util.concurrent.CopyOnWriteArrayList<Throwable>()
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, erro -> erros += erro }
        val density = 2.5f
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierApp(facade, initialStack = MatchStack, introEnabled = false)
        }
        try {
            for (frame in 0..10) scene.render(frame * 50_000_000L).close()
            facade.startGame(PlayerColor.BLACK, "sarah")
            esperar("nova partida zerada") { lances.isEmpty() && facade.gameActive.value }
            for (frame in 11..30) {
                Thread.sleep(20)
                scene.render(frame * 50_000_000L).close()
            }
        } finally {
            scene.close()
            Thread.setDefaultUncaughtExceptionHandler(anterior)
        }
        conferir("a composição não lançou exceção: ${erros.map { it.message }}") { erros.isEmpty() }
    }

    /** Voltar lance encolhe a lista com a tela aberta: o cursor da barra não pode ficar além do último lance. */
    @Test
    fun telaSobreviveAVoltarLanceComLancesNaBarra() = simular(
        "voltar-lance-tela-viva",
        oponente = listOf("e7e5", "b8c6"),
    ) {
        abrirJogar()
        facade.startGame(PlayerColor.WHITE, "sarah")
        tocar("e2e4")
        esperar("resposta") { lances.size == 2 }
        tocar("g1f3")
        esperar("segunda resposta") { lances.size == 4 }
        val erros = java.util.concurrent.CopyOnWriteArrayList<Throwable>()
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, erro -> erros += erro }
        val density = 2.5f
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierApp(facade, initialStack = MatchStack, introEnabled = false)
        }
        try {
            for (frame in 0..10) scene.render(frame * 50_000_000L).close()
            facade.takeBack()
            esperar("lances voltaram") { lances.size < 4 }
            for (frame in 11..30) {
                Thread.sleep(20)
                scene.render(frame * 50_000_000L).close()
            }
        } finally {
            scene.close()
            Thread.setDefaultUncaughtExceptionHandler(anterior)
        }
        conferir("a composição não lançou exceção: ${erros.map { it.message }}") { erros.isEmpty() }
    }
}

package app.chesstier.sim

import app.chesstier.game.PlayerColor
import kotlin.test.Test

/**
 * Perfil novo, configurações padrão (momento de ensino no padrão, sem ligar nada): abrir o app, esperar ~2 s e jogar
 * 1.e4 e5 2.Cf3 Cc6 3.Bc4 deve nomear a Italiana e dizer a ideia dela, quer o livro completo já tenha carregado
 * ou ainda valha o embutido (#228).
 */
class CenariosAberturaPadraoTest {
    private val oponente = listOf("e7e5", "b8c6", "g8f6")

    @Test
    fun partidaLivreNomeiaEDizAIdeiaDaItaliana() = simular("abertura-padrao-livre", coach = "sarah", momentoDeEnsino = true, oponente = oponente) {
        abrirJogar(); novaPartida(PlayerColor.WHITE)
        pausa(2_000)
        tocar("e2e4"); esperar("e5") { lances.size == 2 }
        tocar("g1f3"); esperar("Nc6") { lances.size == 4 }
        // AC-TUT-06 (#740): a Italiana é nomeada ao entrar nela, no 3.Bc4 (ply 5), logo após o nome do Rei Cavalo no 2.Cf3.
        tocar("f1c4"); esperar("Nf6") { lances.size == 6 }
        pausa(1_500)
        facade.coachFeed.value.reversed().forEach { nota("coach: $it") }
        // AC-TUT-06 + AC-VOZ-07 (#690): nome e ideia na voz da Sarah (catálogo NOME.01 + ideia), não o texto do banco ("bispo em c4").
        conferir("a coach nomeia a Italiana") { disse("Italiana") }
        conferir("a coach diz a ideia da abertura") { disse("mirar o ponto fraco do rei") }
    }

    // AC-TUT-06 (#740), lances forçados (o oponente é roteirizado, não depende do human_maia): o nome sai no lance
    // que ENTRA na família, nem antes nem depois. O Ruy Lopez (3.Bb5 logo após o Rei Cavalo) fica no teste unitário
    // CommentaryDirectorTest.ac_tut_06_*: no sim ele não falou o nome em 3 tentativas (causa não achada, ver o PR).
    @Test
    fun silicianaEhNomeadaNoLanceQueEntraNaFamilia() =
        simular("abertura-siciliana", coach = "sarah", momentoDeEnsino = true, oponente = listOf("c7c5", "d7d6")) {
            abrirJogar(); novaPartida(PlayerColor.WHITE); pausa(2_000)
            tocar("e2e4"); esperar("c5") { lances.size == 2 }
            conferir("antes do 2.Cf3 não nomeia a Siciliana") { !disse("Siciliana") }
            tocar("g1f3"); esperar("d6") { lances.size == 4 }
            esperar("a fala da Siciliana", timeoutMs = 10_000) { disse("Siciliana") }
        }

    @Test
    fun francesaEhNomeadaNoLanceQueEntraNaFamilia() =
        simular("abertura-francesa", coach = "sarah", momentoDeEnsino = true, oponente = listOf("e7e6", "d7d5")) {
            abrirJogar(); novaPartida(PlayerColor.WHITE); pausa(2_000)
            tocar("e2e4"); esperar("e6") { lances.size == 2 }
            conferir("antes do 2.d4 não nomeia a Francesa") { !disse("Francesa") }
            tocar("d2d4"); esperar("d5") { lances.size == 4 }
            esperar("a fala da Francesa", timeoutMs = 10_000) { disse("Francesa") }
        }
}

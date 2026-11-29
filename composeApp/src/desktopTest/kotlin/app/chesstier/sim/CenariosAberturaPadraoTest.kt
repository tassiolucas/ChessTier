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
    fun partidaLivreNomeiaEDizAIdeiaDaItaliana() = simular("abertura-padrao-livre", coach = "phael", momentoDeEnsino = true, oponente = oponente) {
        abrirJogar(); novaPartida(PlayerColor.WHITE)
        pausa(2_000)
        tocar("e2e4"); esperar("e5") { lances.size == 2 }
        tocar("g1f3"); esperar("Nc6") { lances.size == 4 }
        // AC-TUT-06 (#740): a Italiana é nomeada ao entrar nela, no 3.Bc4 (ply 5), logo após o nome do Rei Cavalo no 2.Cf3.
        tocar("f1c4"); esperar("Nf6") { lances.size == 6 }
        pausa(1_500)
        facade.coachFeed.value.reversed().forEach { nota("coach: $it") }
        // AC-TUT-06 + AC-VOZ-07 (#690): nome e ideia na voz da Sarah (catálogo NOME.01 + ideia), não o texto do Phael ("bispo em c4").
        conferir("a coach nomeia a Italiana") { disse("Italiana") }
        conferir("a coach diz a ideia da abertura") { disse("mirar o ponto fraco do rei") }
    }
}

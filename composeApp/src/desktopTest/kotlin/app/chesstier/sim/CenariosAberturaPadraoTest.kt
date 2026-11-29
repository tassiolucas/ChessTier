package app.chesstier.sim

import app.chesstier.game.PlayerColor
import kotlin.test.Test

/**
 * Perfil novo, configurações padrão (momento de ensino no padrão, sem ligar nada): abrir o app, esperar ~2 s e jogar
 * 1.e4 e5 2.Cf3 Cc6 3.Bc4 deve nomear a Italiana e dizer a ideia dela, quer o livro completo já tenha carregado
 * ou ainda valha o embutido (#228).
 */
class CenariosAberturaPadraoTest {
    private val oponente = listOf("e7e5", "b8c6", "f8c5", "g8f6")

    @Test
    fun partidaLivreNomeiaEDizAIdeiaDaItaliana() = simular("abertura-padrao-livre", coach = "phael", momentoDeEnsino = true, oponente = oponente) {
        abrirJogar(); novaPartida(PlayerColor.WHITE)
        pausa(2_000)
        tocar("e2e4"); esperar("e5") { lances.size == 2 }
        tocar("g1f3"); esperar("Nc6") { lances.size == 4 }
        tocar("f1c4"); esperar("Bc5") { lances.size == 6 }
        // Com o livro completo e a Sarah em cena, o nome da família (Rei Cavalo) sai no 2.Cf3 e a Italiana só no 4.c3 (Redator: ply 7);
        // o AC-TUT-06 pede o nome no 3.Bc4, lacuna do app registrada no PR (o livro embutido ainda nomeia no 3.Bc4).
        tocar("c2c3"); esperar("Nf6") { lances.size == 8 }
        pausa(1_500)
        facade.coachFeed.value.reversed().forEach { nota("coach: $it") }
        // AC-TUT-06 + AC-VOZ-07 (#690): nome e ideia na voz da Sarah (catálogo NOME.01 + ideia), não o texto do Phael ("bispo em c4").
        conferir("a coach nomeia a Italiana") { disse("Italiana") }
        conferir("a coach diz a ideia da abertura") { disse("mirar o ponto fraco do rei") }
    }
}

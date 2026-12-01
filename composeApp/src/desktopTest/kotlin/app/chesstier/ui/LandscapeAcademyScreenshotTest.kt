package app.chesstier.ui

import kotlin.test.Test

/** AC-LAY-01 (paisagem 640x360 e 800x360, fonte 1x e 1,3x, dia e noite): Academia: táticas, finais, meio-jogo e aberturas. Um teste por tela. */
class LandscapeAcademyScreenshotTest : LandscapeScreenshotSupport() {
    @Test fun taticaDiaria() = verify("tatica-diaria")
    @Test fun taticaTema() = verify("tatica-tema")
    @Test fun finalAula() = verify("final-aula")
    @Test fun finalTreino() = verify("final-treino")
    @Test fun meioJogoAula() = verify("meio-jogo-aula")
    @Test fun meioJogoTreino() = verify("meio-jogo-treino")
    @Test fun aberturasFicha() = verify("aberturas-ficha")
    @Test fun aberturasTreino() = verify("aberturas-treino")
    @Test fun aberturasTreinoCartas() = verify("aberturas-treino-cartas")
    @Test fun aberturasLista() = verify("aberturas-lista")

    companion object {
        val SCREENS = listOf("tatica-diaria", "tatica-tema", "final-aula", "final-treino", "meio-jogo-aula", "meio-jogo-treino", "aberturas-ficha", "aberturas-treino", "aberturas-treino-cartas", "aberturas-lista")
    }
}

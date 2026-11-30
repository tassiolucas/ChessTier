package app.chesstier.ui

import kotlin.test.Test

/** AC-LAY-01 (paisagem 640x360 e 800x360, fonte 1x e 1,3x, dia e noite): Abas, Treino livre, Jogo livre e telas soltas. Um teste por tela. */
class LandscapeTabsScreenshotTest : LandscapeScreenshotSupport() {
    @Test fun treinoLivreLista() = verify("treino-livre-lista")
    @Test fun treinoLivre() = verify("treino-livre")
    @Test fun jogoLivreAba() = verify("jogo-livre-aba")
    @Test fun abaInicio() = verify("aba-inicio")
    @Test fun abaJogoLivre() = verify("aba-jogo-livre")
    @Test fun abaLicoes() = verify("aba-licoes")
    @Test fun abaAcademia() = verify("aba-academia")
    @Test fun abaColecionaveis() = verify("aba-colecionaveis")
    @Test fun partidaLivreConfigurar() = verify("partida-livre-configurar")
    @Test fun partidaLivreConfigurarRitmo() = verify("partida-livre-configurar-ritmo")
    @Test fun tabuleirosDosTutores() = verify("tabuleiros-dos-tutores")
    @Test fun videosDosTutores() = verify("videos-dos-tutores")
    @Test fun escolherTabuleiro() = verify("escolher-tabuleiro")
    @Test fun boasVindas() = verify("boas-vindas")

    companion object {
        val SCREENS = listOf("treino-livre-lista", "treino-livre", "jogo-livre-aba", "aba-inicio", "aba-jogo-livre", "aba-licoes", "aba-academia", "aba-colecionaveis", "partida-livre-configurar", "partida-livre-configurar-ritmo", "tabuleiros-dos-tutores", "videos-dos-tutores", "escolher-tabuleiro", "boas-vindas")
    }
}

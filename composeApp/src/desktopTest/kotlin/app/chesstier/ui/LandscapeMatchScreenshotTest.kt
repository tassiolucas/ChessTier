package app.chesstier.ui

import kotlin.test.Test

/** AC-LAY-01 (paisagem 640x360 e 800x360, fonte 1x e 1,3x, dia e noite): Partida e partida de lição. Um teste por tela. */
class LandscapeMatchScreenshotTest : LandscapeScreenshotSupport() {
    @Test fun partidaLivre() = verify("partida-livre")
    @Test fun partidaBalaoLongo() = verify("partida-balao-longo")
    @Test fun partidaEnsinoPainel() = verify("partida-ensino-painel")
    @Test fun partidaRevisaoFim() = verify("partida-revisao-fim")
    @Test fun licaoPartida() = verify("licao-partida")
    @Test fun licaoPartidaOpcoes() = verify("licao-partida-opcoes")

    companion object {
        val SCREENS = listOf("partida-livre", "partida-balao-longo", "partida-ensino-painel", "partida-revisao-fim", "licao-partida", "licao-partida-opcoes")
    }
}

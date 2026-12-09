package app.chesstier.ui

import kotlin.test.Test

/**
 * AC-LAY-01 / #521: o desafio do tutor do andar em paisagem (640x360 e 914x411 dp, fonte 1x e 1,3x, dia e noite): a partida contra o Raffi
 * (tabuleiro à esquerda pela altura, o resto à direita) e a tela "Desafiar Raffi". Reprova tabuleiro fora da altura e texto cortado.
 */
class LandscapeChallengeScreenshotTest : LandscapeScreenshotSupport() {
    @Test fun desafioTutorPartida() = verify("desafio-tutor-partida", SIZES)
    @Test fun desafioTutorAbertura() = verify("desafio-tutor-abertura", SIZES)

    companion object {
        val SCREENS = listOf("desafio-tutor-partida", "desafio-tutor-abertura")
        private val SIZES = listOf(640 to 360, 914 to 411)
    }
}

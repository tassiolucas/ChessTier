package app.chesstier.ui

import kotlin.test.Test

/** AC-LAY-01 (paisagem 640x360 e 800x360, fonte 1x e 1,3x, dia e noite): Lições, Primeiros passos e notação. Um teste por tela. */
class LandscapeLessonsScreenshotTest : LandscapeScreenshotSupport() {
    @Test fun pegueAPecaSemDefesa() = verify("pegue-a-peca-sem-defesa")
    @Test fun licao1TorreBispoDama() = verify("licao-1-torre-bispo-dama")
    @Test fun licaoExercicio() = verify("licao-exercicio")
    @Test fun primeirosPassos() = verify("primeiros-passos")
    @Test fun primeirosPassosTabuleiro() = verify("primeiros-passos-tabuleiro")
    @Test fun primeirosPassosBoard() = verify("primeiros-passos-board")
    @Test fun primeirosPassosStartPosition() = verify("primeiros-passos-start-position")
    @Test fun primeirosPassosPiece() = verify("primeiros-passos-piece")
    @Test fun primeirosPassosChallenge() = verify("primeiros-passos-challenge")
    @Test fun primeirosPassosValues() = verify("primeiros-passos-values")
    @Test fun primeirosPassosCapture() = verify("primeiros-passos-capture")
    @Test fun primeirosPassosFinish() = verify("primeiros-passos-finish")
    @Test fun primeirosPassosTest() = verify("primeiros-passos-test")
    @Test fun notacaoLista() = verify("notacao-lista")
    @Test fun notacaoMvKnight() = verify("notacao-mv-knight")
    @Test fun notacaoPickKnight() = verify("notacao-pick-knight")
    @Test fun notacaoGmReply() = verify("notacao-gm-reply")
    @Test fun notacaoGmSeqOpen() = verify("notacao-gm-seq-open")

    companion object {
        val SCREENS = listOf("pegue-a-peca-sem-defesa", "licao-1-torre-bispo-dama", "licao-exercicio", "primeiros-passos", "primeiros-passos-tabuleiro", "primeiros-passos-board", "primeiros-passos-start-position", "primeiros-passos-piece", "primeiros-passos-challenge", "primeiros-passos-values", "primeiros-passos-capture", "primeiros-passos-finish", "primeiros-passos-test", "notacao-lista", "notacao-mv-knight", "notacao-pick-knight", "notacao-gm-reply", "notacao-gm-seq-open")
    }
}

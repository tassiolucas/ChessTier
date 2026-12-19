import os
import re
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")


def ler(p):
    with open(os.path.join(ROOT, p), encoding="utf-8") as f:
        return f.read()


MAIN = "composeApp/src/iosMain/kotlin/app/chesstier/MainViewController.kt"
VIDEO = "composeApp/src/iosMain/kotlin/app/chesstier/ui/NativeIntroVideo.ios.kt"
CRASH = "shared/src/iosMain/kotlin/app/chesstier/platform/CrashHandler.ios.kt"
LOG = "shared/src/iosMain/kotlin/app/chesstier/platform/Log.ios.kt"


class CapturaDeCrashIosTest(unittest.TestCase):
    """AC-REL-14: o build do TestFlight fechava sozinho ao abrir, sem deixar rastro; agora a causa sai no log e em crash-last.txt."""

    def test_ganchos_kotlin_e_objc_instalados(self):
        t = ler(CRASH)
        self.assertIn("setUnhandledExceptionHook", t)
        self.assertIn("NSSetUncaughtExceptionHandler", t)
        self.assertIn("crash-last.txt", t)
        self.assertIn("formatCrashReport", t)

    def test_ganchos_instalados_antes_de_criar_o_facade(self):
        t = ler(MAIN)
        self.assertIn("installCrashHandlers()", t)
        self.assertLess(t.index("installCrashHandlers()"), t.index("createDefaultFacade()"))

    def test_facade_nao_e_global_de_topo(self):
        # Global de topo inicializa na primeira leitura do arquivo, antes dos ganchos e numa ordem que muda entre Debug e Release.
        self.assertNotRegex(ler(MAIN), r"(?m)^(private )?val facade\s*=")

    def test_excecao_da_inicializacao_vai_para_o_log(self):
        t = ler(MAIN)
        self.assertIn("CoroutineExceptionHandler", t)
        self.assertIn("logError(", t)

    def test_log_do_ios_vai_para_o_log_do_sistema(self):
        # println num app do TestFlight, sem o Xcode ligado, não aparece em lugar nenhum.
        t = ler(LOG)
        self.assertIn("NSLog", t)
        self.assertNotIn("println(", t)

    def test_arquivos_mostra_a_pasta_do_app(self):
        y = ler("iosApp/project.yml")
        self.assertRegex(y, r"(?m)^        UIFileSharingEnabled:\s*true\s*$")
        self.assertRegex(y, r"(?m)^        LSSupportsOpeningDocumentsInPlace:\s*true\s*$")


class TelaDoCrashAnteriorTest(unittest.TestCase):
    """AC-REL-14: na abertura seguinte ao crash, tela com o texto (rolável), Copiar e Continuar; o arquivo fica em Library/Caches."""

    def test_arquivo_em_library_caches_e_nao_em_documents(self):
        t = ler(CRASH)
        self.assertIn("NSCachesDirectory", t)
        self.assertNotIn("NSDocumentDirectory", t)

    def test_tela_tem_texto_rolavel_copiar_e_continuar(self):
        t = ler("composeApp/src/commonMain/kotlin/app/chesstier/ui/PreviousCrashScreen.kt")
        for trecho in ("O app fechou na última vez", "verticalScroll", "onCopy", '"Copiar"', '"Continuar"'):
            self.assertIn(trecho, t)

    def test_main_mostra_a_tela_e_continuar_apaga(self):
        t = ler(MAIN)
        self.assertIn("PreviousCrashScreen(", t)
        self.assertIn("previous.dismiss()", t)
        self.assertIn("UIPasteboard", t)


class VideoIosTest(unittest.TestCase):
    """AC-REL-14: no iOS 26 o vídeo aparecia como tela branca (só o som). A layer do filme tem de ser a da própria view."""

    def setUp(self):
        self.t = ler(VIDEO)
        self.code = "\n".join(l for l in self.t.splitlines() if not l.lstrip().startswith("//"))

    def test_view_usa_avplayerlayer_como_layer_da_propria_view(self):
        self.assertIn("UIViewMeta", self.code)
        self.assertRegex(self.code, r"override fun layerClass\(\)[^\n]*=\s*AVPlayerLayer")

    def test_layer_nao_e_posicionada_a_mao(self):
        # layer.frame = rect (rect na posição da tela, não 0,0) e addSublayer deixavam o filme fora da view.
        self.assertNotIn("addSublayer", self.code)
        self.assertNotRegex(self.code, r"layer\.frame\s*=")
        self.assertNotIn("onResize", self.code)

    def test_fundo_preto_e_nunca_o_branco_do_sistema(self):
        self.assertRegex(self.code, r"backgroundColor\s*=\s*UIColor\.blackColor")


class LivroDeAceiteCrashTest(unittest.TestCase):
    def test_item_ac_rel_14_no_livro_e_no_status(self):
        self.assertIn("### AC-REL-14", ler("docs/aceite/release.md"))
        self.assertIn('"AC-REL-14"', ler("docs/aceite/status.json"))


if __name__ == "__main__":
    unittest.main()

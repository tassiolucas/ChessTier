import importlib.util
import os
import subprocess
import tempfile
import unittest

_spec = importlib.util.spec_from_file_location("prints_scope", os.path.join(os.path.dirname(os.path.abspath(__file__)), "prints-scope.py"))
ps = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ps)

UI = "composeApp/src/commonMain/kotlin/app/chesstier/ui/"


class PrintsScopeTest(unittest.TestCase):
    """Gate de prints só em PR de UI ou recurso visual, e só nas áreas tocadas (pedido do Dono, 28/11; sem id AC- no livro)."""

    def test_pr_so_de_docs_nao_roda_prints(self):
        run, groups = ps.scope(["docs/aceite/layout.md", "README.md", "shared/src/commonMain/kotlin/app/chesstier/Foo.kt", ".github/workflows/android.yml"])
        self.assertFalse(run)
        self.assertEqual([], groups)

    def test_diff_vazio_nao_roda(self):
        self.assertEqual((False, []), ps.scope([]))

    def test_tela_da_academia_roda_so_academia(self):
        self.assertEqual((True, ["Academia"]), ps.scope([UI + "academy/AcademyHomeScreen.kt", "docs/x.md"]))

    def test_home_e_progress_rodam_so_inicio(self):
        self.assertEqual((True, ["Inicio"]), ps.scope([UI + "home/HomeHubScreen.kt", UI + "progress/KnowledgeProgressScreen.kt"]))

    def test_historico_de_partidas_roda_so_inicio(self):
        self.assertEqual((True, ["Inicio"]), ps.scope([UI + "history/MatchHistoryScreen.kt", UI + "history/MatchReplayScreen.kt"]))

    def test_duas_areas_somam_na_ordem_do_gate(self):
        self.assertEqual((True, ["Inicio", "Academia"]), ps.scope([UI + "academy/MiddlegameRoute.kt", UI + "home/EloTank.kt"]))

    def test_pasta_compartilhada_roda_todas(self):
        for p in [UI + "kit/DsButton.kt", UI + "match/MatchContent.kt", UI + "Theme.kt", UI + "Widgets.kt", UI + "training/TrainingScreen.kt", UI + "NovaPastaQualquer/X.kt"]:
            self.assertEqual((True, ps.GROUPS), ps.scope([p]), p)

    def test_pasta_importada_por_outras_areas_inclui_todas_elas(self):
        _, groups = ps.scope([UI + "lessons/MistakeReviewScreen.kt"])
        self.assertEqual(["JogoLivre", "Licoes", "Academia"], groups)

    def test_ui_de_outras_plataformas_conta(self):
        self.assertEqual((True, ps.GROUPS), ps.scope(["composeApp/src/androidMain/kotlin/app/chesstier/ui/ReduceMotion.android.kt"]))

    def test_recursos_visuais_rodam_todas(self):
        for p in [
            "composeApp/src/commonMain/composeResources/drawable/x.png",
            "composeApp/src/commonMain/composeResources/font/Archivo.ttf",
            "composeApp/src/commonMain/composeResources/values/strings.xml",
            "composeApp/src/androidMain/res/drawable/ic.xml",
            "composeApp/src/desktopTest/goldens/prints/home/retrato.png",
            "docs/qa/mapa-de-telas.json",
            "composeApp/src/desktopTest/kotlin/app/chesstier/gate/PrintGate.kt",
            ".github/workflows/tests.yml",
        ]:
            self.assertEqual((True, ps.GROUPS), ps.scope([p]), p)

    def test_recurso_nao_visual_nao_roda(self):
        self.assertFalse(ps.scope(["composeApp/src/commonMain/composeResources/files/puzzles.json", "composeApp/src/commonMain/kotlin/app/chesstier/data/X.kt"])[0])

    def test_main_sem_diff_roda_tudo_e_git_quebrado_tambem(self):
        with tempfile.TemporaryDirectory() as d:
            for args, want in [(["--all"], "run=true"), (["a", "b"], "run=true")]:
                out = subprocess.run(["python3", "-I", os.path.join(os.path.dirname(os.path.abspath(__file__)), "prints-scope.py"), *args], cwd=d, capture_output=True, text=True).stdout
                self.assertIn(want, out)
                self.assertIn('"Academia"', out)


if __name__ == "__main__":
    unittest.main()

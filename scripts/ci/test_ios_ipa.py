import os
import re
import stat
import subprocess
import tempfile
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
WF = os.path.join(ROOT, ".github/workflows/ios-ipa.yml")
SH = os.path.join(ROOT, "scripts/ci/ios-ipa.sh")
DOC = os.path.join(ROOT, "docs/work/qa/ios-ipa.md")


def ler(p):
    with open(p, encoding="utf-8") as f:
        return f.read()


class WorkflowIosIpaTest(unittest.TestCase):
    """AC-REL-12: .ipa iOS não assinado, sob demanda, sem segredos, na cota grátis (macOS conta 10x)."""

    def setUp(self):
        self.t = ler(WF)

    def test_gatilho_so_manual(self):
        # Sem push/pull_request/schedule: macOS gasta 10x e o plano grátis tem ~200 min de macOS por mês.
        bloco = re.search(r"^on:\n(.*?)(?=^\S)", self.t, re.S | re.M).group(1)
        self.assertRegex(bloco, r"^  workflow_dispatch:", "falta workflow_dispatch")
        for g in ("push", "pull_request", "schedule", "workflow_run", "pull_request_target"):
            self.assertNotRegex(bloco, r"^  %s:" % g, "gatilho automático proibido: " + g)
        self.assertRegex(bloco, r"(?m)^    inputs:\n      ref:", "input opcional 'ref'")

    def test_macos_hospedado(self):
        self.assertRegex(self.t, r"runs-on:\s*macos-(15|26|latest)\b")
        self.assertNotIn("vars.CI_RUNNER", self.t)  # nossos runners são Linux

    def test_fila_sem_cancelar(self):
        m = re.search(r"^concurrency:\n(.*?)(?=^\S)", self.t, re.S | re.M)
        self.assertIsNotNone(m, "falta concurrency")
        self.assertRegex(m.group(1), r"(?m)group:\s*ios-ipa\s*$")
        self.assertRegex(m.group(1), r"cancel-in-progress:\s*false")

    def test_sem_segredos_e_sem_assinatura(self):
        self.assertNotIn("secrets.", self.t)
        self.assertIn("CODE_SIGNING_ALLOWED=NO", self.t)
        self.assertIn("CODE_SIGNING_REQUIRED=NO", self.t)
        self.assertIn("xcodebuild", self.t)
        self.assertIn("archive", self.t)
        self.assertRegex(self.t, r"Payload")

    def test_artefato_ios_ipa_com_sha_e_tres_dias(self):
        m = re.search(r"uses:\s*actions/upload-artifact@\S+\n(.*?)(?=\n\s*- |\n\S|\Z)", self.t, re.S)
        self.assertIsNotNone(m, "falta upload-artifact")
        self.assertRegex(m.group(1), r"name:\s*ios-ipa-\$\{\{\s*steps\.\w+\.outputs\.sha\s*\}\}")
        self.assertRegex(m.group(1), r"(?m)retention-days:\s*3\s*$")

    def test_tem_cache_e_timeout(self):
        self.assertIn("timeout-minutes", self.t)
        for c in (".konan", "gradle"):
            self.assertIn(c, self.t)


class PoliticaRetencaoIosTest(unittest.TestCase):
    def test_politica_conhece_ios_ipa(self):
        # O teste de retenção só aprova artefato listado; ios-ipa fica 3 dias.
        pol = ler(os.path.join(ROOT, "scripts/ci/test_retencao_artefatos.py"))
        self.assertIn("ios-ipa", pol)


class ScriptIosIpaTest(unittest.TestCase):
    def test_executavel_e_sintaxe(self):
        self.assertTrue(os.stat(SH).st_mode & stat.S_IXUSR)
        subprocess.run(["bash", "-n", SH], check=True)

    def test_dispara_espera_e_baixa_com_gh_falso(self):
        with tempfile.TemporaryDirectory() as d:
            bin_, out, log = os.path.join(d, "bin"), os.path.join(d, "out"), os.path.join(d, "gh.log")
            os.makedirs(bin_)
            gh = os.path.join(bin_, "gh")
            with open(gh, "w") as f:
                f.write(
                    '#!/usr/bin/env bash\necho "$*" >> "%s"\n'
                    'case "$1 $2" in\n'
                    '  "run list") echo 4242;;\n'
                    '  "run download") mkdir -p "${@: -1}"; echo ipa > "${@: -1}/app.ipa";;\n'
                    "esac\n" % log
                )
            os.chmod(gh, 0o755)
            env = {**os.environ, "PATH": bin_ + ":" + os.environ["PATH"], "IOS_IPA_POLL": "0"}
            r = subprocess.run(["bash", SH, "v1.2.3", out], capture_output=True, text=True, env=env)
            self.assertEqual(0, r.returncode, r.stderr)
            chamadas = ler(log)
            self.assertIn("workflow run ios-ipa.yml --ref v1.2.3", chamadas)
            self.assertIn("run watch 4242", chamadas)
            self.assertIn("run download 4242", chamadas)
            self.assertTrue(os.path.exists(os.path.join(out, "app.ipa")))

    def test_sem_argumento_falha(self):
        r = subprocess.run(["bash", SH], capture_output=True, text=True)
        self.assertNotEqual(0, r.returncode)


class DocIosIpaTest(unittest.TestCase):
    def test_doc_cobre_o_essencial(self):
        t = ler(DOC)
        for k in ("gh workflow run ios-ipa.yml --ref", "Sideloadly", "AltStore", "7 dias", "3 apps", "minutos"):
            self.assertIn(k, t)


class LivroDeAceiteTest(unittest.TestCase):
    def test_item_ac_rel_12_no_livro_e_no_status(self):
        self.assertIn("### AC-REL-12", ler(os.path.join(ROOT, "docs/aceite/release.md")))
        self.assertIn('"AC-REL-12"', ler(os.path.join(ROOT, "docs/aceite/status.json")))


if __name__ == "__main__":
    unittest.main()

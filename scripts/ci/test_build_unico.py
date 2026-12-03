import os
import re
import subprocess
import tempfile
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
GATE = os.path.join(ROOT, "scripts/ci/sem-recompilar.sh")


def workflow(nome):
    return open(os.path.join(ROOT, ".github/workflows", nome), encoding="utf-8").read()


def job(texto, nome):
    m = re.search(r"^  %s:\n(.*?)(?=^  \S|\Z)" % re.escape(nome), texto, re.S | re.M)
    assert m, "job %s não encontrado" % nome
    return m.group(1)


def sem_comentarios(texto):
    return "\n".join(l for l in texto.splitlines() if not l.lstrip().startswith("#"))


class PipefailTest(unittest.TestCase):
    """`gradlew | tee` só reprova o job com pipefail: o shell padrão `run` do Actions não liga."""

    def test_workflows_com_tee_usam_shell_bash_explicito(self):
        for nome in ("tests.yml", "regression.yml"):
            w = workflow(nome)
            self.assertIn("| tee", w)
            self.assertRegex(w, r"(?m)^defaults:\n  run:\n    shell: bash$", nome)


class BuildUnicoPrTest(unittest.TestCase):
    """Pedido do Dono (Tássio, 03/12; infra de CI, sem id AC- no livro): UM build por SHA, os demais jobs só testam.
    #815/#816: o APK debug do SHA sai como artefato `apk-debug`."""

    def setUp(self):
        self.t = workflow("tests.yml")

    def test_so_o_job_build_compila(self):
        for nome in ("shared", "compose-unit", "prints"):
            corpo = sem_comentarios(job(self.t, nome))
            self.assertRegex(corpo, r"needs:\s*(build|\[[^\]]*\bbuild\b[^\]]*\])", nome)
            self.assertIn("modo: restaurar", corpo, nome)
            self.assertIn("sem-recompilar.sh", corpo, nome)
        b = sem_comentarios(job(self.t, "build"))
        for tarefa in (":shared:jvmTestClasses", ":composeApp:desktopTestClasses", ":composeApp:assembleDebug"):
            self.assertIn(tarefa, b)
        self.assertIn("modo: preparar", b)
        self.assertIn("modo: publicar", b)

    def test_pr_nao_compila_release(self):
        self.assertNotIn("assembleRelease", self.t)
        self.assertNotIn("bundleRelease", self.t)
        self.assertNotRegex(self.t, r"(?m)^  apk:")

    def test_release_so_no_push_da_main(self):
        a = workflow("android.yml")
        self.assertRegex(a, r"(?s)push:\s*\n\s*branches: \[main\]")
        self.assertIn("bundleRelease", job(a, "tamanho"))

    def test_apk_debug_publicado_com_sha_e_sem_segredos(self):
        b = sem_comentarios(job(self.t, "build"))
        self.assertRegex(b, r"name:\s*apk-debug\b")
        self.assertRegex(b, r"retention-days:\s*3\b")
        self.assertIn("ChessTier-debug-${SHA::8}.apk", b)
        passo = b[b.index("Publicar APK debug"):]
        self.assertNotIn("secrets.", passo)
        self.assertNotIn("release", passo)

    def test_agregador_espera_o_build(self):
        agg = job(self.t, "testes")
        self.assertRegex(agg, r"needs:\s*\[[^\]]*\bbuild\b")



class RegressivoBuildUnicoTest(unittest.TestCase):
    def setUp(self):
        self.r = workflow("regression.yml")

    def test_shards_consomem_o_build(self):
        for nome in ("shared", "desktop"):
            corpo = sem_comentarios(job(self.r, nome))
            self.assertRegex(corpo, r"needs:\s*build", nome)
            self.assertIn("modo: restaurar", corpo, nome)
            self.assertIn("sem-recompilar.sh", corpo, nome)
        self.assertIn("modo: publicar", sem_comentarios(job(self.r, "build")))

    def test_padrao_de_cinco_shards_e_apk_para_o_gate(self):
        self.assertIn('"[0,1,2,3,4]"', self.r.replace("'", '"'))
        self.assertRegex(sem_comentarios(job(self.r, "build")), r"name:\s*apk-debug\b")

    def test_agregador_espera_o_build(self):
        self.assertRegex(job(self.r, "regressivo"), r"needs:\s*\[build,")


class AgendamentosTest(unittest.TestCase):
    def test_mutacao_semanal(self):
        q = workflow("qualidade.yml")
        self.assertRegex(q, r'cron:\s*"\d+ \d+ \* \* \d"')  # um dia da semana, não "* * *"
        self.assertNotRegex(q, r'cron:\s*"\d+ \d+ \* \* \*"')

    def test_emulador_sem_schedule_mas_manual_e_label(self):
        e = workflow("emulador.yml")
        self.assertNotIn("schedule:", sem_comentarios(e))
        self.assertIn("workflow_dispatch:", e)
        self.assertIn("labeled", e)


class SemRecompilarTest(unittest.TestCase):
    """O portão que prova no log que o job não recompilou: vermelho com compile executado, verde com FROM-CACHE."""

    def roda(self, log):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "g.log")
            open(f, "w").write(log)
            return subprocess.run(["bash", GATE, f], capture_output=True, text=True, env={**os.environ, "GITHUB_STEP_SUMMARY": os.devnull})

    def test_verde_com_from_cache_e_up_to_date(self):
        r = self.roda("> Task :shared:compileKotlinJvm FROM-CACHE\n> Task :composeApp:compileKotlinDesktop UP-TO-DATE\n> Task :shared:compileJava NO-SOURCE\n> Task :shared:jvmTest\n")
        self.assertEqual(r.returncode, 0, r.stderr)

    def test_vermelho_se_compile_executou(self):
        r = self.roda("> Task :shared:compileKotlinJvm FROM-CACHE\n> Task :composeApp:compileKotlinDesktop\n> Task :shared:jvmTest\n")
        self.assertEqual(r.returncode, 1)
        self.assertIn("compileKotlinDesktop", r.stderr)

    def test_vermelho_sem_nenhuma_tarefa_compile(self):
        self.assertEqual(self.roda("> Task :shared:jvmTest\n").returncode, 1)


if __name__ == "__main__":
    unittest.main()

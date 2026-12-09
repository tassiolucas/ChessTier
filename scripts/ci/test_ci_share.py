import os
import re
import subprocess
import tempfile
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
GH = os.path.join(ROOT, ".github")
SCRIPT = os.path.join(ROOT, "scripts/ci/ci-share.sh")

# Pedido do Dono (05/12, "Artifact storage quota has been hit"; infra de CI, sem id AC- no livro docs/aceite):
# o build compartilhado entre jobs vai por /ci-share (pasta do host), com DONE no fim, sem depender de upload de artefato;
# sem /ci-share cai no artefato; só o upload do apk-debug pode falhar sem derrubar o job.


def le(rel):
    with open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return f.read()


def passo(texto, nome_re):
    """Corpo do passo (`- name: ...`) cujo nome casa com nome_re."""
    for m in re.finditer(r"^( *)- (?:name|uses): (.*?)\n(.*?)(?=^\1- |\Z)", texto, re.S | re.M):
        if re.search(nome_re, m.group(2) + m.group(3).split("\n")[0]) or re.search(nome_re, m.group(0).split("\n")[0]):
            return m.group(0)
    raise AssertionError("passo não encontrado: " + nome_re)


class CiShareScriptTest(unittest.TestCase):
    def roda(self, raiz, *args, run="100", tentativa="1"):
        env = {**os.environ, "CI_SHARE": raiz, "GITHUB_RUN_ID": run, "GITHUB_RUN_ATTEMPT": tentativa}
        return subprocess.run(["bash", SCRIPT, *args], capture_output=True, text=True, env=env)

    def pacote(self, d):
        p = os.path.join(d, "pacote")
        os.makedirs(p, exist_ok=True)
        with open(os.path.join(p, "cache.tgz"), "w") as f:
            f.write("dados")
        return p

    def test_publica_com_done_e_localiza(self):
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz)
            r = self.roda(raiz, "publicar", self.pacote(d))
            self.assertEqual("local=true", r.stdout.strip(), r.stderr)
            self.assertTrue(os.path.isfile(raiz + "/100-1/cache.tgz"))
            self.assertTrue(os.path.isfile(raiz + "/100-1/DONE"))
            self.assertEqual("dir=" + raiz + "/100-1", self.roda(raiz, "localizar").stdout.strip())

    def test_sem_ci_share_cai_no_artefato(self):
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "nao-existe")
            self.assertEqual("local=false", self.roda(raiz, "publicar", self.pacote(d)).stdout.strip())
            self.assertEqual("dir=", self.roda(raiz, "localizar").stdout.strip())

    def test_pasta_sem_done_nao_vale(self):
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz + "/100-1")
            open(raiz + "/100-1/cache.tgz", "w").close()  # publicação interrompida: sem DONE
            r = self.roda(raiz, "localizar")
            self.assertNotEqual(0, r.returncode)

    def test_rerun_de_jobs_acha_o_build_da_tentativa_anterior(self):
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz)
            self.roda(raiz, "publicar", self.pacote(d), tentativa="1")
            r = self.roda(raiz, "localizar", tentativa="2")
            self.assertEqual("dir=" + raiz + "/100-1", r.stdout.strip(), r.stderr)

    def test_apagar_remove_so_o_run(self):
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz)
            self.roda(raiz, "publicar", self.pacote(d), run="100")
            self.roda(raiz, "publicar", self.pacote(d), run="101")
            self.roda(raiz, "apagar", run="100")
            self.assertEqual(["101-1"], os.listdir(raiz))


class ApkPorShaTest(unittest.TestCase):
    """#885 (infra de CI, sem id AC- no livro docs/aceite): o APK de cada SHA fica em /ci-share/apk/<sha> por 3 dias,
    mesmo com a cota de artefatos estourada (run 47546014895 não deixou o apk-debug em lugar nenhum)."""
    SHA = "c" * 40

    def roda(self, raiz, *args):
        env = {**os.environ, "CI_SHARE": raiz, "GITHUB_RUN_ID": "100", "GITHUB_RUN_ATTEMPT": "1"}
        return subprocess.run(["bash", SCRIPT, *args], capture_output=True, text=True, env=env)

    def pasta_apk(self, d):
        p = os.path.join(d, "apk-debug"); os.makedirs(p)
        open(os.path.join(p, "ChessTier-debug-cccccccc.apk"), "w").write("apk")
        open(os.path.join(p, "SHA"), "w").write(self.SHA + "\n")
        return p

    def test_publica_o_apk_por_sha_com_done(self):
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz)
            r = self.roda(raiz, "publicar-apk", self.pasta_apk(d))
            self.assertEqual("local=true", r.stdout.strip(), r.stderr)
            dest = os.path.join(raiz, "apk", self.SHA)
            self.assertTrue(os.path.isfile(dest + "/ChessTier-debug-cccccccc.apk"))
            self.assertTrue(os.path.isfile(dest + "/DONE"))

    def test_sem_ci_share_publicar_apk_diz_local_false(self):
        with tempfile.TemporaryDirectory() as d:
            r = self.roda(os.path.join(d, "nao-existe"), "publicar-apk", self.pasta_apk(d))
            self.assertEqual("local=false", r.stdout.strip(), r.stderr)

    def test_apagar_do_run_nao_leva_o_apk(self):
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz)
            self.roda(raiz, "publicar-apk", self.pasta_apk(d))
            self.roda(raiz, "apagar")
            self.assertTrue(os.path.isdir(os.path.join(raiz, "apk", self.SHA)))

    def test_podar_guarda_o_apk_por_3_dias_e_tira_depois(self):
        import time
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz)
            self.roda(raiz, "publicar-apk", self.pasta_apk(d))
            dest = os.path.join(raiz, "apk", self.SHA)
            self.roda(raiz, "podar")
            self.assertTrue(os.path.isdir(dest), "a poda de 2 dias dos runs não pode levar a pasta apk")
            dois_dias = time.time() - 2.5 * 86400
            os.utime(dest, (dois_dias, dois_dias)); os.utime(raiz + "/apk", (dois_dias, dois_dias))
            self.roda(raiz, "podar")
            self.assertTrue(os.path.isdir(dest), "com 2,5 dias o APK ainda tem de estar lá")
            quatro_dias = time.time() - 4 * 86400
            os.utime(dest, (quatro_dias, quatro_dias))
            self.roda(raiz, "podar")
            self.assertFalse(os.path.exists(dest))


class ApkReleaseTest(unittest.TestCase):
    """AC-REL-10 (#509, PR #906): o APK release (R8) do smoke fica em /ci-share/apk-release/<sha> (DONE por último, 3 dias)
    para o QA instalar no emulador; sem /ci-share, artefato `apk-release` de 1 dia."""
    SHA = "d" * 40

    def roda(self, raiz, *args):
        env = {**os.environ, "CI_SHARE": raiz, "GITHUB_RUN_ID": "100", "GITHUB_RUN_ATTEMPT": "1"}
        return subprocess.run(["bash", SCRIPT, *args], capture_output=True, text=True, env=env)

    def pasta(self, d):
        p = os.path.join(d, "apk-release"); os.makedirs(p)
        open(os.path.join(p, "ChessTier-release-dddddddd.apk"), "w").write("apk")
        open(os.path.join(p, "SHA"), "w").write(self.SHA + "\n")
        return p

    def test_publica_em_apk_release_com_done_e_sem_tocar_em_apk(self):
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz)
            r = self.roda(raiz, "publicar-apk-release", self.pasta(d))
            self.assertEqual("local=true", r.stdout.strip(), r.stderr)
            dest = os.path.join(raiz, "apk-release", self.SHA)
            self.assertTrue(os.path.isfile(dest + "/ChessTier-release-dddddddd.apk"))
            self.assertTrue(os.path.isfile(dest + "/DONE"))
            self.assertFalse(os.path.exists(os.path.join(raiz, "apk")))

    def test_sem_ci_share_diz_local_false(self):
        with tempfile.TemporaryDirectory() as d:
            r = self.roda(os.path.join(d, "nao-existe"), "publicar-apk-release", self.pasta(d))
            self.assertEqual("local=false", r.stdout.strip(), r.stderr)

    def test_podar_guarda_3_dias_e_a_poda_dos_runs_nao_leva(self):
        import time
        with tempfile.TemporaryDirectory() as d:
            raiz = os.path.join(d, "share"); os.makedirs(raiz)
            self.roda(raiz, "publicar-apk-release", self.pasta(d))
            dest = os.path.join(raiz, "apk-release", self.SHA)
            velho = time.time() - 2.5 * 86400
            os.utime(dest, (velho, velho)); os.utime(raiz + "/apk-release", (velho, velho))
            self.roda(raiz, "podar")
            self.assertTrue(os.path.isdir(dest))
            velho = time.time() - 4 * 86400
            os.utime(dest, (velho, velho))
            self.roda(raiz, "podar")
            self.assertFalse(os.path.exists(dest))

    def test_release_smoke_publica_em_ci_share_e_so_sem_ela_sobe_artefato_de_1_dia(self):
        t = le(".github/workflows/release-smoke.yml")
        self.assertIn("ci-share.sh publicar-apk-release apk-release", t)
        up = passo(t, r"Publicar APK release")
        self.assertIn("steps.apkshare.outputs.local != 'true'", up)
        self.assertIn("name: apk-release", up)
        self.assertIn("retention-days: 1", up)
        self.assertLess(t.index("publicar-apk-release"), t.index("name: apk-release"))
        self.assertIn("assina-release-debug.sh", t)


class FiacaoDoWorkflowTest(unittest.TestCase):
    def test_build_nao_sobe_artefato_quando_publica_em_ci_share(self):
        acao = le(".github/actions/build-compartilhado/action.yml")
        self.assertIn("ci-share.sh publicar", acao)
        up = passo(acao, r"artefato, só sem /ci-share")
        self.assertIn("steps.share.outputs.local != 'true'", up)
        self.assertIn("upload-artifact", up)

    def test_consumidores_restauram_de_ci_share_e_caem_no_artefato(self):
        acao = le(".github/actions/build-compartilhado/action.yml")
        self.assertIn("ci-share.sh localizar", acao)
        down = passo(acao, r"Baixar o build do SHA")
        self.assertIn("steps.local.outputs.dir == ''", down)
        self.assertIn("download-artifact", down)
        restaura = passo(acao, r"Restaurar o build do SHA")
        self.assertIn("PASTA_LOCAL", restaura)

    def test_so_o_upload_do_apk_tolera_falha_no_job_build(self):
        for wf in ("tests.yml", "regression.yml"):
            t = le(".github/workflows/" + wf)
            build = re.search(r"^  build:\n(.*?)(?=^  \S|\Z)", t, re.S | re.M).group(1)
            apk = passo(build, r"Publicar APK debug")
            self.assertIn("continue-on-error: true", apk, wf)
            self.assertIn("retention-days: 1", apk, wf)
            # nenhum outro passo do job build é continue-on-error (o build em si não pode ser engolido)
            self.assertEqual(1, build.count("continue-on-error: true"), wf)

    def test_job_build_publica_o_apk_em_ci_share_antes_do_artefato(self):
        for wf in ("tests.yml", "regression.yml"):
            t = le(".github/workflows/" + wf)
            build = re.search(r"^  build:\n(.*?)(?=^  \S|\Z)", t, re.S | re.M).group(1)
            self.assertIn("ci-share.sh publicar-apk apk-debug", build, wf)
            self.assertLess(build.index("publicar-apk"), build.index("actions/upload-artifact"), wf)

    def test_agregadores_liberam_o_ci_share(self):
        for wf in ("tests.yml", "regression.yml"):
            self.assertIn("ci-share.sh apagar", le(".github/workflows/" + wf), wf)


if __name__ == "__main__":
    unittest.main()

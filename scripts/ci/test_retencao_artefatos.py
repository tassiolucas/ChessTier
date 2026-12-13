import glob
import os
import re
import subprocess
import tarfile
import tempfile
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
GH = os.path.join(ROOT, ".github")
PUBLICAR = os.path.join(GH, "actions/build-compartilhado/publicar.sh")

# Pedido do Dono (05/12, run 47490105079: "Artifact storage quota has been hit"; infra de CI, sem id AC- no livro de aceite),
# (o .ipa do iOS, AC-REL-12, não é artefato: vai como asset de release, que não conta nesta cota)
# reforçado em 07/12 (a cota encheu de novo mesmo com o /ci-share). Retenção mínima: 1 dia para tudo que um PR sobe
# (build-cache, APK, prints, telas, simulador, relatórios, emulador); só o relatório semanal (33 KB) fica 7.
POLITICA = [
    (r"build-cache|r8-mapping", 1),
    (r"apk-debug|apk-release|ChessTier-debug", 1),
    (r"prints-.*|galeria-prints|screenshots-.*|tour-screenshots-.*|simulador-.*|emulador-.*", 1),
    (r"relatorios-.*", 1),
    (r"portoes-de-qualidade", 7),
]


def arquivos():
    return sorted(glob.glob(GH + "/workflows/*.yml") + glob.glob(GH + "/actions/*/action.yml"))


def uploads():
    """(arquivo, nome do artefato sem ${{ }}, retention-days ou None) de cada passo upload-artifact."""
    achados = []
    for f in arquivos():
        with open(f, encoding="utf-8") as fh:
            texto = fh.read()
        for m in re.finditer(r"uses:\s*actions/upload-artifact@\S+\n(.*?)(?=\n\s*- |\n\S|\Z)", texto, re.S):
            corpo = m.group(1)
            nome = re.search(r"^\s*name:\s*(.+?)\s*$", corpo, re.M).group(1)
            ret = re.search(r"^\s*retention-days:\s*(\d+)", corpo, re.M)
            # nome vindo de input da action composta: o valor real é o default do input `nome`.
            if nome == "${{ inputs.nome }}":
                nome = "build-cache"
            nome = re.sub(r"\$\{\{.*?\}\}", "X", nome)
            achados.append((os.path.relpath(f, ROOT), nome, int(ret.group(1)) if ret else None))
    return achados


class RetencaoArtefatosTest(unittest.TestCase):
    def test_ha_uploads_para_checar(self):
        self.assertGreaterEqual(len(uploads()), 10)

    def test_todo_artefato_tem_retencao_explicita_da_politica(self):
        for arq, nome, ret in uploads():
            alvo = [d for pad, d in POLITICA if re.fullmatch(pad, nome)]
            self.assertTrue(alvo, "%s: artefato %s fora da política de retenção" % (arq, nome))
            self.assertEqual(alvo[0], ret, "%s: %s deveria ter retention-days %s, tem %s" % (arq, nome, alvo[0], ret))

    def test_build_cache_tem_nome_padrao_e_um_dia(self):
        acao = open(os.path.join(GH, "actions/build-compartilhado/action.yml"), encoding="utf-8").read()
        self.assertRegex(acao, r"nome:\s*\n\s*description:.*\n\s*default: build-cache")
        self.assertRegex(acao, r"retention-days:\s*1\b")


class ApagaBuildCacheTest(unittest.TestCase):
    """O build-cache só serve dentro do próprio run: quando o run passa, o agregador o apaga (API, sem ação de terceiros)."""

    def agregador(self, wf, job):
        t = open(os.path.join(GH, "workflows", wf), encoding="utf-8").read()
        return re.search(r"^  %s:\n(.*?)(?=^  \S|\Z)" % job, t, re.S | re.M).group(1)

    def test_agregadores_apagam_build_cache_com_sucesso(self):
        for wf, job in (("tests.yml", "testes"), ("regression.yml", "regressivo")):
            corpo = self.agregador(wf, job)
            self.assertIn("actions: write", corpo, wf)
            self.assertIn("apagar-artefato.sh", corpo, wf)
            self.assertIn("build-cache", corpo, wf)
            self.assertIn("continue-on-error: true", corpo, wf)  # falha ao apagar não reprova o run (a retenção de 1 dia cobre)


class EmpacotamentoTest(unittest.TestCase):
    def empacota(self, env_extra=None):
        """Roda publicar.sh numa pasta de cache falsa; devolve (arquivos gerados, entradas do pacote)."""
        with tempfile.TemporaryDirectory() as d:
            cache, out = os.path.join(d, "cache"), os.path.join(d, "out")
            os.makedirs(cache)
            for i in range(3):
                with open(os.path.join(cache, "e%d" % i), "w") as f:
                    f.write("x" * 1000)
            env = {**os.environ, "GRADLE_LOCAL_CACHE_DIR": cache, **(env_extra or {})}
            subprocess.run(["bash", PUBLICAR, out], check=True, capture_output=True, env=env)
            nomes = sorted(os.listdir(out))
            entradas = []
            if nomes == ["cache.tgz"]:
                with tarfile.open(os.path.join(out, "cache.tgz")) as t:
                    entradas = t.getnames()
            return nomes, entradas

    def test_um_unico_arquivo_para_o_upload(self):
        self.assertEqual(1, len(self.empacota()[0]))

    def test_zstd_quando_disponivel(self):
        tem_zstd = subprocess.run(["bash", "-c", "command -v zstd"], capture_output=True).returncode == 0
        if not tem_zstd:
            self.skipTest("sem zstd neste ambiente (o runner do CI tem)")
        self.assertEqual(["cache.tar.zst"], self.empacota()[0])

    def test_cai_para_gzip_sem_zstd(self):
        with tempfile.TemporaryDirectory() as bin_sem:  # PATH só com o que o script usa, sem zstd
            for c in ("tar", "gzip", "mkdir", "ls", "du", "cut", "wc", "dirname", "bash", "env"):
                p = subprocess.run(["bash", "-c", "command -v " + c], capture_output=True, text=True).stdout.strip()
                if p:
                    os.symlink(p, os.path.join(bin_sem, c))
            nomes, entradas = self.empacota({"PATH": bin_sem})
        self.assertEqual(["cache.tgz"], nomes)
        self.assertTrue(any(n.endswith("e0") for n in entradas), entradas)


if __name__ == "__main__":
    unittest.main()

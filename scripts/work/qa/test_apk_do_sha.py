import os
import stat
import subprocess
import tempfile
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..")
SCRIPT = os.path.join(ROOT, "scripts/work/qa/apk-do-sha.sh")
SHA = "a" * 40

# gh falso: responde às chamadas que o script faz e grava os argumentos de cada uma em $GH_LOG.
GH_FALSO = r'''#!/usr/bin/env bash
echo "$*" >> "$GH_LOG"
case "$1 $2" in
  "pr view") echo "$GH_PR_SHA" ;;
  "api repos/"*) echo "$GH_SHA" ;;
  "run list")
    wf=""; while [ $# -gt 0 ]; do [ "$1" = "-w" ] && wf="$2"; shift; done
    case "$wf" in
      tests.yml) [ -n "${GH_RUNS_TESTS:-}" ] && echo "$GH_RUNS_TESTS ${GH_STATUS:-completed}" ;;
      regression.yml) [ -n "${GH_RUNS_REGRESSION:-}" ] && echo "$GH_RUNS_REGRESSION completed" ;;
    esac ;;
  "run download")
    d=""; while [ $# -gt 0 ]; do [ "$1" = "-D" ] && d="$2"; shift; done
    # GH_APK_NA_TENTATIVA=N: o artefato só existe a partir da N-ésima tentativa (build ainda rodando antes disso).
    n=$(( $(cat "$GH_LOG.n" 2>/dev/null || echo 0) + 1 )); echo $n > "$GH_LOG.n"
    [ "$n" -ge "${GH_APK_NA_TENTATIVA:-1}" ] || exit 1
    mkdir -p "$d"; echo apk > "$d/ChessTier-debug-${GH_SHA:0:8}.apk"; echo "${GH_ARTEFATO_SHA:-$GH_SHA}" > "$d/SHA" ;;
esac
'''


class ApkDoShaTest(unittest.TestCase):
    """Pedido do Dono (03/12; infra de QA, sem id AC-): dado SHA ou PR, achar o run com o build daquele SHA e baixar `apk-debug`."""

    def roda(self, arg, **env):
        with tempfile.TemporaryDirectory() as d:
            gh = os.path.join(d, "bin", "gh")
            os.makedirs(os.path.dirname(gh))
            open(gh, "w").write(GH_FALSO)
            os.chmod(gh, os.stat(gh).st_mode | stat.S_IXUSR)
            log = os.path.join(d, "gh.log")
            e = {**os.environ, "PATH": os.path.dirname(gh) + ":" + os.environ["PATH"], "GH_LOG": log, "GH_SHA": SHA,
                 "GH_PR_SHA": SHA, **env}
            e.setdefault("APK_PASSO_S", "0.01")
            r = subprocess.run(["bash", SCRIPT, arg, os.path.join(d, "saida")], capture_output=True, text=True, env=e)
            calls = open(log).read() if os.path.exists(log) else ""
            return r, calls

    def test_sha_acha_o_run_do_tests_yml_e_baixa(self):
        r, calls = self.roda(SHA[:8], GH_RUNS_TESTS="111")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("run list", calls)
        self.assertIn("--commit " + SHA, calls)
        self.assertRegex(calls, r"run download 111 .*-n apk-debug")
        self.assertTrue(r.stdout.strip().endswith(".apk"), r.stdout)

    def test_pr_resolve_o_head_do_pr(self):
        r, calls = self.roda("816", GH_RUNS_TESTS="222")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("pr view 816", calls)
        self.assertIn("run download 222", calls)

    def test_cai_para_o_regressivo_da_tag(self):
        r, calls = self.roda("v1.2.0", GH_RUNS_TESTS="", GH_RUNS_REGRESSION="333")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("run download 333", calls)

    def test_pr_empilhado_acha_o_run_pelo_head_sha_e_nao_pela_base(self):
        # #833 (infra de QA, sem id AC-): PR empilhado (base != main). O run é achado só pelo head SHA, sem filtro de branch.
        r, calls = self.roda("827", GH_RUNS_TESTS="444")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("--commit " + SHA, calls)
        self.assertNotRegex(calls, r"run list .*(-b|--branch|--base)")
        self.assertIn("run download 444", calls)

    def test_espera_o_build_em_andamento_em_vez_de_mandar_compilar(self):
        # #833: o QA do #827 achou "sem apk-debug" com o build do SHA ainda rodando (o artefato sobe no fim do job build).
        r, calls = self.roda("827", GH_RUNS_TESTS="555", GH_STATUS="in_progress", GH_APK_NA_TENTATIVA="3",
                             APK_ESPERA_S="5")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("aguardando", r.stderr)
        self.assertTrue(r.stdout.strip().endswith(".apk"), r.stdout)

    def test_run_concluido_sem_apk_nao_espera_e_explica(self):
        r, _ = self.roda("827", GH_RUNS_TESTS="666", GH_APK_NA_TENTATIVA="99", APK_ESPERA_S="5")
        self.assertNotEqual(r.returncode, 0)
        self.assertNotIn("aguardando", r.stderr)
        self.assertIn("tests.yml#666(completed)", r.stderr)
        self.assertIn("base do PR", r.stderr)

    def test_falha_se_nao_ha_run_com_build_do_sha(self):
        r, _ = self.roda(SHA[:8])
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("nenhum run", r.stderr)

    def test_falha_se_o_apk_baixado_e_de_outro_sha(self):
        r, _ = self.roda(SHA[:8], GH_RUNS_TESTS="111", GH_ARTEFATO_SHA="b" * 40)
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("outro commit", r.stderr)


if __name__ == "__main__":
    unittest.main()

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
      tests.yml) echo "${GH_RUNS_TESTS:-}" ;;
      regression.yml) echo "${GH_RUNS_REGRESSION:-}" ;;
    esac ;;
  "run download")
    d=""; while [ $# -gt 0 ]; do [ "$1" = "-D" ] && d="$2"; shift; done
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

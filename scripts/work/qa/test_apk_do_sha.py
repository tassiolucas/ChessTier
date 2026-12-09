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
  "api repos/"*"/actions/runs/"*)
    # GH_APK_NA_TENTATIVA=N: o artefato só existe a partir da N-ésima consulta (build ainda rodando antes disso).
    # GH_SEM_ARTEFATO="id ...": runs sem apk-debug válido (nunca subiu, ou expired=true). A saída é a do --jq: a contagem.
    id=$(echo "$2" | sed -E 's#.*/runs/([0-9]+)/.*#\1#')
    n=$(( $(cat "$GH_LOG.n" 2>/dev/null || echo 0) + 1 )); echo $n > "$GH_LOG.n"
    case " ${GH_SEM_ARTEFATO:-} " in *" $id "*) echo 0 ;; *) [ "$n" -ge "${GH_APK_NA_TENTATIVA:-1}" ] && echo 1 || echo 0 ;; esac ;;
  "api repos/"*) echo "$GH_SHA" ;;
  "run list")
    [ -z "${GH_TRAVA:-}" ] || sleep 30   # gh travado (rede): o script precisa cortar sozinho
    wf=""; while [ $# -gt 0 ]; do [ "$1" = "-w" ] && wf="$2"; shift; done
    case "$wf" in
      # GH_RUNS_TESTS: "id" ou várias linhas "id status conclusão", do mais novo ao mais antigo.
      tests.yml) [ -n "${GH_RUNS_TESTS:-}" ] && printf '%s\n' "$GH_RUNS_TESTS" | awk -v s="${GH_STATUS:-completed}" 'NF==1{print $1, s, "success"; next}{print}' ;;
      release-smoke.yml) [ -n "${GH_RUNS_SMOKE:-}" ] && echo "$GH_RUNS_SMOKE completed success" ;;
      regression.yml) [ -n "${GH_RUNS_REGRESSION:-}" ] && echo "$GH_RUNS_REGRESSION completed success" ;;
    esac ;;
  "run download")
    d=""; while [ $# -gt 0 ]; do [ "$1" = "-D" ] && d="$2"; shift; done
    mkdir -p "$d"; echo apk > "$d/ChessTier-debug-${GH_SHA:0:8}.apk"; echo "${GH_ARTEFATO_SHA:-$GH_SHA}" > "$d/SHA" ;;
esac
'''


class ApkDoShaTest(unittest.TestCase):
    """Pedido do Dono (03/12; infra de QA, sem id AC-): dado SHA ou PR, achar o run com o build daquele SHA e baixar `apk-debug`."""

    def roda(self, arg, *flags, **env):
        with tempfile.TemporaryDirectory() as d:
            gh = os.path.join(d, "bin", "gh")
            os.makedirs(os.path.dirname(gh))
            open(gh, "w").write(GH_FALSO)
            os.chmod(gh, os.stat(gh).st_mode | stat.S_IXUSR)
            log = os.path.join(d, "gh.log")
            e = {**os.environ, "PATH": os.path.dirname(gh) + ":" + os.environ["PATH"], "GH_LOG": log, "GH_SHA": SHA,
                 "GH_PR_SHA": SHA, **env}
            e.setdefault("APK_PASSO_S", "0.01")
            r = subprocess.run(["bash", SCRIPT, *flags, arg, os.path.join(d, "saida")], capture_output=True, text=True, env=e)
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
        self.assertIn("tests.yml#666(completed/success)", r.stderr)
        self.assertIn("base do PR", r.stderr)

    def test_espera_esgotada_sai_com_3_para_o_chamador_compilar(self):
        # Gate v16 item 2 (infra de QA, sem id AC-): run sem artefato e ainda rodando não pode esperar sem limite.
        import time
        t = time.time()
        r, _ = self.roda("827", GH_RUNS_TESTS="777", GH_STATUS="in_progress", GH_APK_NA_TENTATIVA="999", APK_ESPERA_S="2")
        self.assertEqual(r.returncode, 3, r.stderr)
        self.assertIn("COMPILE", r.stderr)
        self.assertLess(time.time() - t, 20)

    def test_sem_artefato_em_run_concluido_tambem_sai_com_3(self):
        r, _ = self.roda("827", GH_RUNS_TESTS="666", GH_APK_NA_TENTATIVA="99", APK_ESPERA_S="5")
        self.assertEqual(r.returncode, 3, r.stderr)

    def test_gh_travado_e_cortado_pelo_limite_proprio(self):
        import time
        t = time.time()
        r, _ = self.roda(SHA[:8], GH_RUNS_TESTS="111", GH_TRAVA="1", GH_LIMITE_S="1", APK_ESPERA_S="2")
        self.assertEqual(r.returncode, 3, r.stderr)
        self.assertLess(time.time() - t, 20)

    def test_origin_main_e_branch_resolvem_para_o_sha(self):
        # #885: `origin/main` e nomes de branch (também com barra) têm de virar o SHA, sem mandar `origin/` para a API.
        for alvo, ref in (("origin/main", "main"), ("main", "main"), ("origin/feat/x", "feat/x"),
                          ("refs/heads/feat/x", "feat/x")):
            r, calls = self.roda(alvo, GH_RUNS_TESTS="111")
            self.assertEqual(r.returncode, 0, alvo + r.stderr)
            self.assertIn("api repos/tassiolucas/ChessTier/commits/" + ref + " ", calls + " ", alvo)
            self.assertIn("--commit " + SHA, calls, alvo)

    def test_usa_o_apk_do_ci_share_sem_consultar_o_github(self):
        # #885: com a cota de artefatos estourada o APK do SHA está em /ci-share/apk/<sha>; não precisa de run nem de artefato.
        with tempfile.TemporaryDirectory() as share:
            dest = os.path.join(share, "apk", SHA); os.makedirs(dest)
            open(os.path.join(dest, "ChessTier-debug-aaaaaaaa.apk"), "w").write("apk")
            open(os.path.join(dest, "SHA"), "w").write(SHA + "\n")
            open(os.path.join(dest, "DONE"), "w").close()
            r, calls = self.roda(SHA[:8], CI_SHARE=share)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertTrue(r.stdout.strip().endswith(".apk"), r.stdout)
            self.assertNotIn("run list", calls)
            self.assertNotIn("run download", calls)

    def test_ci_share_sem_done_ou_de_outro_sha_cai_no_artefato(self):
        with tempfile.TemporaryDirectory() as share:
            dest = os.path.join(share, "apk", SHA); os.makedirs(dest)
            open(os.path.join(dest, "x.apk"), "w").write("apk")   # publicação interrompida: sem DONE
            open(os.path.join(dest, "SHA"), "w").write("b" * 40)
            r, calls = self.roda(SHA[:8], CI_SHARE=share, GH_RUNS_TESTS="111")
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertIn("run download 111", calls)

    # AC-REL-10 (#509, PR #906): o QA instala o APK release (R8) do SHA no emulador; --release o busca em /ci-share/apk-release
    # ou no artefato `apk-release` do release-smoke.yml, e nunca confunde com o apk-debug.
    def test_release_usa_o_ci_share_apk_release_sem_consultar_o_github(self):
        with tempfile.TemporaryDirectory() as share:
            dest = os.path.join(share, "apk-release", SHA); os.makedirs(dest)
            open(os.path.join(dest, "ChessTier-release-aaaaaaaa.apk"), "w").write("apk")
            open(os.path.join(dest, "SHA"), "w").write(SHA + "\n")
            open(os.path.join(dest, "DONE"), "w").close()
            r, calls = self.roda(SHA[:8], "--release", CI_SHARE=share)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertIn("release", r.stdout.strip())
            self.assertNotIn("run download", calls)

    def test_release_nao_pega_o_apk_debug_do_ci_share(self):
        with tempfile.TemporaryDirectory() as share:
            dest = os.path.join(share, "apk", SHA); os.makedirs(dest)
            open(os.path.join(dest, "d.apk"), "w").write("apk")
            open(os.path.join(dest, "SHA"), "w").write(SHA + "\n")
            open(os.path.join(dest, "DONE"), "w").close()
            r, calls = self.roda(SHA[:8], "--release", CI_SHARE=share)
            self.assertEqual(r.returncode, 3, r.stderr)
            self.assertNotIn("tests.yml", calls)

    def test_release_baixa_o_artefato_apk_release_do_release_smoke(self):
        r, calls = self.roda(SHA[:8], "--release", GH_RUNS_SMOKE="333")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("-w release-smoke.yml", calls)
        self.assertRegex(calls, r"run download 333 .*-n apk-release")

    def test_outro_sha_continua_exit_1(self):
        r, _ = self.roda(SHA[:8], GH_RUNS_TESTS="111", GH_ARTEFATO_SHA="b" * 40)
        self.assertEqual(r.returncode, 1)

    def test_pega_o_run_mais_antigo_com_artefato_quando_o_mais_novo_nao_tem(self):
        # #852 (infra de QA, sem id AC-): 2 runs do mesmo SHA, o mais novo sem apk-debug válido; deve baixar o mais antigo.
        r, calls = self.roda("848", GH_RUNS_TESTS="900 completed failure\n800 completed success", GH_SEM_ARTEFATO="900")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("run download 800", calls)
        self.assertNotIn("run download 900", calls)

    def test_ignora_run_cancelado_mais_novo(self):
        # #852: run cancelado (mesmo que o artefato exista) não é escolhido; vale o run concluído anterior.
        r, calls = self.roda("848", GH_RUNS_TESTS="900 completed cancelled\n800 completed success")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("run download 800", calls)
        self.assertNotIn("run download 900", calls)

    def test_tests_yml_vem_antes_do_regression_mesmo_com_run_antigo(self):
        # #852: só cai no regression.yml se nenhum run de Testes do SHA tiver o artefato.
        r, calls = self.roda("848", GH_RUNS_TESTS="900 completed failure\n800 completed success",
                             GH_RUNS_REGRESSION="700", GH_SEM_ARTEFATO="900")
        self.assertIn("run download 800", calls)
        self.assertNotIn("run download 700", calls)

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

import glob
import os
import re
import unittest

WORKFLOWS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".github", "workflows")

# O texto exato da guarda. Forma aceita no `if:` do job: a guarda sozinha, ou `(<guarda>) && (<if existente>)`.
# Qualquer outra combinação (`||`, guarda no fim, guarda dentro de um OR) deixa o fork passar e é reprovada.
GUARD = "github.event_name != 'pull_request' || github.event.pull_request.head.repo.full_name == github.repository"


def norm(text):
    return re.sub(r"\s+", " ", text).strip()


def top_level_block(lines, key):
    """Linhas (sem o cabeçalho) do bloco `key:` na coluna 0, até a próxima chave da coluna 0."""
    out, inside = [], False
    for ln in lines:
        if re.match(r"^\S", ln) and not ln.startswith("#"):
            inside = ln.split(":")[0].strip().strip("'\"") == key
            if inside and ln.split(":", 1)[1].strip():
                out.append(ln.split(":", 1)[1])  # forma inline: `on: [pull_request]`
            continue
        if inside:
            out.append(ln)
    return out


def triggers(lines):
    block = top_level_block(lines, "on") or top_level_block(lines, "true")
    found = set()
    for ln in block:
        m = re.match(r"^  ([a-z_]+):", ln)
        if m:
            found.add(m.group(1))
        found.update(re.findall(r"[a-z_]+", ln) if not ln.startswith("  ") or "[" in ln else [])
    return found


def jobs(lines):
    """{nome: texto do job}. Cada job é uma chave na coluna 4 de `jobs:` (2 espaços)."""
    result, name = {}, None
    for ln in top_level_block(lines, "jobs"):
        m = re.match(r"^  ([A-Za-z0-9_-]+):\s*$", ln)
        if m:
            name = m.group(1)
            result[name] = []
        elif name is not None:
            result[name].append(ln)
    return {k: "\n".join(v) for k, v in result.items()}


def job_field(body, field):
    """Valor de `field:` na coluna 4 do job (com continuação de várias linhas), ou None."""
    lines = body.split("\n")
    for i, ln in enumerate(lines):
        m = re.match(r"^    %s:\s*(.*)$" % re.escape(field), ln)
        if m:
            value = [m.group(1)]
            for nxt in lines[i + 1:]:
                if re.match(r"^      +\S", nxt) and not re.match(r"^    \S", nxt):
                    value.append(nxt)
                else:
                    break
            text = norm(" ".join(value))
            return re.sub(r"^[>|][+-]?\s*", "", text)
    return None


def is_self_hosted(runs_on):
    return runs_on is not None and ("self-hosted" in runs_on or "vars.CI_RUNNER" in runs_on)


def has_guard(cond):
    if cond is None:
        return False
    cond = cond.strip()
    if cond.startswith("${{") and cond.endswith("}}"):
        cond = cond[3:-2].strip()
    return cond == GUARD or cond.startswith("(" + GUARD + ") && ")


def load():
    out = {}
    for path in sorted(glob.glob(os.path.join(WORKFLOWS, "*.yml"))):
        with open(path, encoding="utf-8") as f:
            out[os.path.basename(path)] = f.read().split("\n")
    return out


def pr_workflows():
    return {n: ls for n, ls in load().items() if "pull_request" in triggers(ls)}


class GuardaRunnerForkTest(unittest.TestCase):
    """Repo público: PR de fork não pode rodar código de estranho nos runners self-hosted do servidor.
    Pedido do Dono (sem id AC- no livro de aceite; item novo a abrir pelo gestor): guarda em todo job self-hosted
    acionável por pull_request, nada de pull_request_target e segredos fora do alcance de fork."""

    def test_varredura_enxerga_os_workflows_de_pr(self):
        # Sem isto a varredura passaria vazia se o parser quebrasse.
        esperados = {"tests.yml", "emulador.yml", "emulador-limpeza.yml", "release-smoke.yml", "voice-gen.yml"}
        self.assertTrue(esperados <= set(pr_workflows()), sorted(pr_workflows()))

    def test_job_self_hosted_de_pr_tem_a_guarda_de_fork(self):
        faltam = []
        for nome, ls in pr_workflows().items():
            for job, body in jobs(ls).items():
                if is_self_hosted(job_field(body, "runs-on")) and not has_guard(job_field(body, "if")):
                    faltam.append("%s:%s" % (nome, job))
        self.assertEqual([], faltam, "job self-hosted acionável por pull_request sem a guarda de fork")

    def test_guarda_reconhece_combinacoes_inseguras(self):
        self.assertTrue(has_guard(GUARD))
        self.assertTrue(has_guard("(%s) && (always())" % GUARD))
        self.assertFalse(has_guard(None))
        self.assertFalse(has_guard("always()"))
        self.assertFalse(has_guard("always() || (%s)" % GUARD))
        self.assertFalse(has_guard("(%s) || always()" % GUARD))

    def test_nenhum_workflow_usa_pull_request_target(self):
        usam = [n for n, ls in load().items() if any(re.match(r"^\s*pull_request_target\b", ln) for ln in ls)]
        self.assertEqual([], usam, "pull_request_target roda com segredos; não use")

    def test_segredo_so_em_job_fechado_para_fork(self):
        vazando = []
        for nome, ls in pr_workflows().items():
            for job, body in jobs(ls).items():
                segredos = set(re.findall(r"secrets\.([A-Z0-9_]+)", body)) - {"GITHUB_TOKEN"}
                if segredos and not has_guard(job_field(body, "if")):
                    vazando.append("%s:%s %s" % (nome, job, sorted(segredos)))
        self.assertEqual([], vazando)

    def test_workflow_de_pr_nao_herda_segredos(self):
        for nome, ls in pr_workflows().items():
            self.assertFalse(any(re.search(r"secrets:\s*inherit", ln) for ln in ls), nome)


if __name__ == "__main__":
    unittest.main()

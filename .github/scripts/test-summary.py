"""Resumo de testes (JUnit XML) para o Step Summary.

Uso:
  test-summary.py [raiz]              resumo dos TEST-*.xml sob a raiz (padrão: .)
  test-summary.py --por-grupo raiz    idem, agrupando pelo 1º diretório sob a raiz (um por shard/artefato)

Lista CADA teste que falhou (classe, teste e mensagem), não só a classe.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET

MAX_MSG = 300


def _cell(text):
    text = " ".join((text or "").split())
    if len(text) > MAX_MSG:
        text = text[:MAX_MSG] + "…"
    return text.replace("|", "\\|").replace("`", "'")


def coletar(raiz):
    """Retorna (totais[executados, falhas, ignorados], lista de (classe, teste, mensagem))."""
    tot = [0, 0, 0]
    falhas = []
    for f in sorted(glob.glob(os.path.join(raiz, "**", "TEST-*.xml"), recursive=True)):
        if "/build/test-results/" not in f.replace(os.sep, "/"):
            continue
        try:
            suite = ET.parse(f).getroot()
        except ET.ParseError:
            falhas.append((os.path.basename(f), "(XML ilegível, o executor provavelmente foi morto)", ""))
            continue
        tot[0] += int(suite.get("tests", 0))
        tot[2] += int(suite.get("skipped", 0))
        for case in suite.iter("testcase"):
            for kind in ("failure", "error"):
                el = case.find(kind)
                if el is not None:
                    tot[1] += 1
                    linhas = (el.text or "").strip().splitlines()
                    msg = el.get("message") or (linhas[0] if linhas else "")
                    falhas.append((case.get("classname") or suite.get("name"), case.get("name"), msg))
                    break
    return tot, falhas


def render_lentos(raiz, limite=15):
    """Tabela das classes de teste mais lentas (atributo time do TEST-*.xml); "" se não há relatório (#554)."""
    classes = []
    for f in glob.glob(os.path.join(raiz, "**", "TEST-*.xml"), recursive=True):
        if "/build/test-results/" not in f.replace(os.sep, "/"):
            continue
        try:
            suite = ET.parse(f).getroot()
            classes.append((float(suite.get("time", 0)), suite.get("name") or os.path.basename(f), int(suite.get("tests", 0))))
        except (ET.ParseError, ValueError):
            continue
    if not classes:
        return ""
    classes.sort(reverse=True)
    total = sum(c[0] for c in classes)
    out = [f"### {min(limite, len(classes))} classes mais lentas (total {total / 60:.1f} min em {len(classes)} classes)\n",
           "| Classe | Testes | Segundos |\n|---|---|---|"]
    out += [f"| `{n}` | {t} | {s:.1f} |" for s, n, t in classes[:limite]]
    return "\n".join(out)


def render(raiz, titulo="Testes"):
    tot, falhas = coletar(raiz)
    out = [f"### {titulo}: {tot[0]} executados, {tot[1]} falharam, {tot[2]} ignorados\n"]
    if falhas:
        out.append("| Classe | Teste | Mensagem |\n|---|---|---|")
        out += [f"| ❌ `{c}` | `{t}` | {_cell(m)} |" for c, t, m in falhas]
    return "\n".join(out), tot, falhas


def main(argv):
    por_grupo = "--por-grupo" in argv
    args = [a for a in argv if not a.startswith("--")]
    raiz = args[0] if args else "."
    if not por_grupo:
        print(render(raiz)[0])
        lentos = render_lentos(raiz)
        if lentos:
            print("\n" + lentos)
        return 0
    grupos = sorted(d for d in os.listdir(raiz) if os.path.isdir(os.path.join(raiz, d))) if os.path.isdir(raiz) else []
    total_falhas, blocos, linhas = 0, [], []
    for g in grupos:
        texto, tot, falhas = render(os.path.join(raiz, g), g)
        total_falhas += len(falhas)
        linhas.append(f"| `{g}` | {tot[0]} | {tot[1]} | {tot[2]} |")
        if falhas:
            blocos.append(texto)
    print(f"## Regressivo: {total_falhas} falha(s) em {len(grupos)} grupo(s) de resultados\n")
    if linhas:
        print("| Grupo | Executados | Falharam | Ignorados |\n|---|---|---|---|")
        print("\n".join(linhas) + "\n")
    print("\n\n".join(blocos) if blocos else "Nenhum teste falhou nos relatórios recebidos." if grupos else "⚠️ Nenhum relatório de teste recebido (shard sem artefato?).")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

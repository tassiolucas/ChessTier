#!/usr/bin/env python3
"""Decide se o gate de prints roda num PR e em quais grupos (abas do mapa de telas).

Uso: python3 -I scripts/ci/prints-scope.py <base> <head>   (lê `git diff --name-only <base> <head>`)
     python3 -I scripts/ci/prints-scope.py --all            (sem diff: roda tudo)
Saída (linhas para $GITHUB_OUTPUT): run=true|false, groups=["Inicio",...], motivo=<texto curto>.

Regra: o gate só roda quando o PR muda UI ou recurso visual. Em dúvida (arquivo de UI fora do
mapa de áreas, erro no git), roda o gate inteiro: errar para mais, nunca para menos.
O regressivo (regression.yml) não usa isto: roda sempre o gate inteiro antes de cada versão.
"""
import json
import re
import subprocess
import sys

GROUPS = ["Inicio", "JogoLivre", "Licoes", "Academia"]

# Pastas de composeApp/src/*/kotlin/app/chesstier/ui/<pasta>/ que só alimentam algumas abas.
# Quem importa a pasta decide (fecho de imports, conferido em 28/11): pasta que ninguém de outra
# área importa fica só na sua aba; pasta usada por várias abas entra em todas elas.
AREA_DIRS = {
    "home": ["Inicio"],
    "progress": ["Inicio"],
    "history": ["Inicio"],  # histórico e partida lance a lance: abertos do Início, ninguém de outra aba importa
    "academy": ["Academia"],
    "badge": ["Inicio", "Licoes", "Academia"],  # home, mapa e Academia/aberturas importam badge
    "map": ["Inicio", "Licoes", "Academia"],    # intro e Academia/aberturas importam map
    "intro": ["Inicio", "Licoes"],
    "lessons": ["JogoLivre", "Licoes", "Academia"],  # revisão de erro (Jogo livre) e táticas da Academia
}
# Arquivos soltos de ui/ que são de uma aba só; o resto de ui/*.kt (tema, widgets, tabuleiro) vale para todas.
AREA_FILES = {
    "BoardPickerScreen.kt": ["Inicio"],
    "FreeSetupScreen.kt": ["JogoLivre"],
}

UI_RE = re.compile(r"^composeApp/src/[^/]+/kotlin/app/chesstier/ui/(?P<rest>.+)$")
# Recursos visuais (imagens, fontes, strings, tema) e a própria infraestrutura do gate: tudo vale para todas as abas.
ALL_RE = [
    re.compile(r"^composeApp/src/[^/]+/composeResources/(drawable|font|values)[^/]*/"),
    re.compile(r"^composeApp/src/[^/]+/res/"),
    re.compile(r"^composeApp/src/desktopTest/goldens/"),
    re.compile(r"^composeApp/src/desktopTest/kotlin/app/chesstier/gate/"),
    re.compile(r"^docs/qa/mapa-de-telas\.json$"),
    re.compile(r"^scripts/qa/prints-gallery\.py$"),
    re.compile(r"^scripts/ci/prints-scope\.py$"),
    re.compile(r"^\.github/workflows/tests\.yml$"),
    re.compile(r"^\.github/actions/"),
    re.compile(r"^composeApp/build\.gradle\.kts$"),
    re.compile(r"^gradle/libs\.versions\.toml$"),
]


def classify(path):
    """Grupos que o arquivo obriga a rodar ([] = nenhum)."""
    m = UI_RE.match(path)
    if m:
        rest = m.group("rest")
        head, _, tail = rest.partition("/")
        if tail:
            return AREA_DIRS.get(head, GROUPS)
        return AREA_FILES.get(rest, GROUPS)
    if any(r.match(path) for r in ALL_RE):
        return GROUPS
    return []


def scope(paths):
    hit = set()
    for p in paths:
        hit.update(classify(p))
    groups = [g for g in GROUPS if g in hit]
    return bool(groups), groups


def main(argv):
    try:
        if argv[1:] == ["--all"]:
            run, groups, why = True, GROUPS, "sem diff (execução manual): gate inteiro"
        else:
            base, head = argv[1], argv[2]
            out = subprocess.run(["git", "diff", "--name-only", base, head], check=True, capture_output=True, text=True).stdout
            paths = [l for l in out.splitlines() if l.strip()]
            run, groups = scope(paths)
            why = f"{len(paths)} arquivos no diff; " + ("áreas: " + ", ".join(groups) if run else "nenhum de UI ou recurso visual")
    except Exception as e:  # sem diff confiável, roda tudo
        run, groups, why = True, GROUPS, f"falha ao ler o diff ({e}): gate inteiro"
    print(f"run={'true' if run else 'false'}")
    print(f"groups={json.dumps(groups)}")
    print(f"motivo={why}")


if __name__ == "__main__":
    main(sys.argv)

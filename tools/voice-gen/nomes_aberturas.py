"""Lote 5 de voz (#759): a fala curta com o nome das aberturas que hoje só aparecem escritas.

Entrada: `data/familias-aberturas-sem-nome.tsv` (nome em português da família e quantas linhas ela tem no livro), a lista que
`VoiceGateInvariantsTest` gera em `shared/build/voice-inventory/` (o teste confere que o arquivo continua igual ao livro).
Saída: a seção `nomes` do `pt-BR.json` da Sarah (id `NOME.040` em diante, texto "Essa é a Defesa Caro-Kann.") e o relatório de custo.
Não usa rede, chave nem API: não gasta crédito. Gerar o áudio é outra etapa (`generate_pack.py --eventos`), só com o OK do Tássio.

Uso:
    python nomes_aberturas.py                 # imprime a lista e a estimativa
    python nomes_aberturas.py --write         # atualiza a seção `nomes` do pt-BR.json (mantém `pronto` já marcado)
    python nomes_aberturas.py --report DIR    # grava lista-110.tsv, lista-110.md e estimativa.md em DIR
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import voice_text as vt  # noqa: E402

ROOT = HERE.parents[1]
FAMILIES = HERE / "data" / "familias-aberturas-sem-nome.tsv"
BANK = ROOT / "composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json"
FIRST_NUMBER = 40  # NOME.01..39 são as falas longas que já existem
TAG = "thoughtful"  # a mesma tag da família NOME no generate_pack.py
FEMININE_HEADS = ("Defesa", "Abertura", "Formação", "Pseudo")  # a primeira palavra decide "Essa é a" ou "Esse é o"
CREDITS_PER_MONTH_CREATOR = 110_000  # docs/specs/tutor-comentarista.md, seção 6.5


def sentence(family: str) -> str:
    return ("Essa é a " if family.split()[0] in FEMININE_HEADS else "Esse é o ") + family + "."


def read_families(path: Path = FAMILIES) -> list[tuple[str, int]]:
    out = []
    for raw in path.read_text(encoding="utf-8").splitlines():
        if raw.strip():
            name, lines = raw.rsplit("\t", 1)
            out.append((name, int(lines)))
    if len({n for n, _ in out}) != len(out):
        raise SystemExit("família repetida em " + str(path))
    return out


def build(families: list[tuple[str, int]]) -> list[dict]:
    return [{"id": f"NOME.{FIRST_NUMBER + i:03d}", "familia": name, "texto": sentence(name), "tag": TAG, "pronto": False}
            for i, (name, _) in enumerate(families)]


def spoken_chars(entries: list[dict]) -> int:
    return sum(len(vt.clean_for_speech(e["texto"])) for e in entries)


def estimate(entries: list[dict]) -> dict:
    chars = spoken_chars(entries)
    tag_chars = sum(len(f"[{e['tag']}] ") for e in entries)  # o generate_pack manda a tag na frente (sent_text)
    return {"falas": len(entries), "caracteres": chars, "com_tag": chars + tag_chars,
            "meia_taxa": chars / 2, "meses_creator_min": chars / CREDITS_PER_MONTH_CREATOR,
            "meses_creator_max": (chars + tag_chars) / CREDITS_PER_MONTH_CREATOR}


def write_bank(entries: list[dict], path: Path = BANK) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))
    ready = {e["id"]: e.get("pronto", False) for e in data.get("nomes", [])}
    data["nomes"] = [{**e, "pronto": ready.get(e["id"], False)} for e in entries]
    path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")


def render_tsv(entries: list[dict], lines: dict[str, int]) -> str:
    rows = ["id\tfamilia\ttexto\tcaracteres\tlinhas_no_livro"]
    rows += [f"{e['id']}\t{e['familia']}\t{e['texto']}\t{len(vt.clean_for_speech(e['texto']))}\t{lines[e['familia']]}" for e in entries]
    return "\n".join(rows) + "\n"


def render_estimate(entries: list[dict]) -> str:
    s = estimate(entries)
    return f"""# Lote 5 (#759): estimativa de créditos do ElevenLabs

Gerada por `tools/voice-gen/nomes_aberturas.py`. **Nenhuma chamada à API; nenhum crédito gasto.**

| Item | Valor |
|---|---:|
| Falas (uma por família de abertura sem clipe com nome) | {s['falas']} |
| Caracteres do texto falado | **{s['caracteres']}** |
| Caracteres mandados à API (com a tag `[{TAG}] ` de cada fala) | {s['com_tag']} |
| Créditos, 1 por caractere do texto falado (piso) | {s['caracteres']} |
| Créditos, se a tag também contar (teto) | {s['com_tag']} |
| Créditos, se o modelo cobrar meia taxa (alguns modelos cobram) | {s['meia_taxa']:.0f} a {s['com_tag'] / 2:.0f} |
| Em meses do plano Creator (~{CREDITS_PER_MONTH_CREATOR:,} créditos) | {s['meses_creator_min']:.3f} a {s['meses_creator_max']:.3f} |

**Confirmar antes de gerar:** o fator do modelo `eleven_v4` na conta e se a tag conta como caractere (o `generate_pack.py --eventos --dry-run` mostra o plano sem chamar a API).
O áudio só é gerado depois do OK do Tássio; até lá a Sarah fala a frase pronta `ABERTURA.livro.N` e o nome fica no texto menor.
"""


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--write", action="store_true", help="atualiza a seção `nomes` do pt-BR.json da Sarah")
    ap.add_argument("--report", type=Path, help="pasta onde gravar lista-110.tsv, lista-110.md e estimativa.md")
    args = ap.parse_args(argv)
    families = read_families()
    entries = build(families)
    lines = dict(families)
    if args.write:
        write_bank(entries)
    if args.report:
        args.report.mkdir(parents=True, exist_ok=True)
        (args.report / "lista-110.tsv").write_text(render_tsv(entries, lines), encoding="utf-8")
        md = ["# Lote 5 (#759): as falas com o nome das aberturas\n", "| id | texto | caracteres | linhas no livro |", "|---|---|---:|---:|"]
        md += [f"| {e['id']} | {e['texto']} | {len(vt.clean_for_speech(e['texto']))} | {lines[e['familia']]} |" for e in entries]
        (args.report / "lista-110.md").write_text("\n".join(md) + "\n", encoding="utf-8")
        (args.report / "estimativa.md").write_text(render_estimate(entries), encoding="utf-8")
    print(render_estimate(entries))
    return 0


if __name__ == "__main__":
    sys.exit(main())

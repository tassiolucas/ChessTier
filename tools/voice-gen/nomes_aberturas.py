"""Lote 5 de voz (#759): a fala curta com o nome das aberturas que hoje só aparecem escritas.

Entrada: `data/familias-aberturas-sem-nome.tsv` (nome em português da família e quantas linhas ela tem no livro), a lista que
`VoiceGateInvariantsTest` gera em `shared/build/voice-inventory/` (o teste confere que o arquivo continua igual ao livro).
Saída: a seção `nomes` do `pt-BR.json` da Sarah (id `NOME.040` em diante, texto "Essa é a Defesa Caro-Kann.") e o relatório de custo.
Não usa rede, chave nem API: não gasta crédito. Gerar o áudio é outra etapa (`generate_pack.py --eventos`), só com o OK do Tássio.

Uso:
    python nomes_aberturas.py                 # imprime a lista e a estimativa
    python nomes_aberturas.py --write         # atualiza a seção `nomes` do pt-BR.json (mantém `pronto` já marcado)
    python nomes_aberturas.py --report DIR    # grava lista.tsv, lista.md e estimativa.md em DIR
    python nomes_aberturas.py --check-pack out_pack/sarah/2              # confere o áudio gerado (duração, volume, manifest); não altera nada
    python nomes_aberturas.py --check-pack out_pack/sarah/2 --mark-ready # idem e, se TUDO passar, marca `pronto=true` nas 98
"""
from __future__ import annotations

import argparse
import json
import re
import statistics
import subprocess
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


# ------------------------------------------------------------ conferência do áudio gerado (depois do OK do Tássio)
VOICE_VERSION = 2  # a `sarah/2` é a do tratamento B; o hash leva a versão
DURATION_MS = (800, 6000)  # "Essa é a Defesa Indiana." ~2 s; o mais longo (Rapport-Jobava) ~3 s
LOUDNESS_TARGET, LOUDNESS_TOLERANCE = -19.0, 3.0  # `loudnorm=I=-19` do MP3_FILTER; clipes curtos fogem um pouco do alvo
TRUE_PEAK_MAX = -1.5  # `loudnorm=TP=-3`, com folga
EXISTING_MANIFEST = ROOT / "shared/src/jvmTest/resources/fixtures/sarah-manifest-2.json"  # as 659 falas já publicadas
_LUFS, _PEAK = re.compile(r"I:\s+(-?[\d.]+) LUFS"), re.compile(r"Peak:\s+(-?[\d.]+) dBFS")


def measure_loudness(mp3: Path) -> tuple[float, float]:
    """(integrated LUFS, true peak dBFS) do MP3, pelo ebur128 do ffmpeg. Só lê o arquivo."""
    run = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", "-i", str(mp3), "-af", "ebur128=peak=true", "-f", "null", "-"],
                         capture_output=True, text=True, check=True)
    lufs, peak = _LUFS.findall(run.stderr), _PEAK.findall(run.stderr)
    if not lufs or not peak:
        raise ValueError(f"ebur128 sem resultado para {mp3.name}")
    return float(lufs[-1]), float(peak[-1])  # o resumo é a última ocorrência


def check_pack(folder: Path, entries: list[dict], measure=measure_loudness, existing_manifest: Path = EXISTING_MANIFEST) -> tuple[list[str], list[dict]]:
    """(problemas, linhas da tabela). Lista vazia de problemas = pode marcar `pronto=true`."""
    problems: list[str] = []
    try:
        manifest = json.loads((folder / "manifest.json").read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return [f"sem manifest.json legível em {folder}"], []
    if (manifest.get("coachId"), manifest.get("voiceVersion")) != ("sarah", VOICE_VERSION):
        problems.append(f"manifest é de {manifest.get('coachId')}/{manifest.get('voiceVersion')}, esperado sarah/{VOICE_VERSION}")
    lines = manifest.get("lines", {})
    # Trava contra publicar um manifest curto por cima do `sarah/2` (a pasta de trabalho errada só teria as 98).
    already = json.loads(existing_manifest.read_text(encoding="utf-8"))["lines"]
    lost = [h for h in already if h not in lines]
    if lost:
        problems.append(f"o manifest perdeu {len(lost)} das {len(already)} falas já publicadas: pasta de trabalho errada, NÃO publique")
    rows = []
    for e in entries:
        digest = vt_hash(e["texto"])
        entry = lines.get(digest)
        if entry is None:
            problems.append(f"{e['id']}: sem clipe no manifest")
            continue
        mp3, align = folder / f"{digest}.mp3", folder / f"{digest}.json"
        if not mp3.is_file() or mp3.stat().st_size != entry.get("bytes"):
            problems.append(f"{e['id']}: MP3 ausente ou com tamanho diferente do manifest")
            continue
        if not align.is_file() or not entry.get("alignment"):
            problems.append(f"{e['id']}: sem JSON de alinhamento")
        if entry.get("id") != e["id"] or entry.get("model") != "eleven_v4":
            problems.append(f"{e['id']}: manifest diz id={entry.get('id')} model={entry.get('model')}")
        ms = entry["durationMs"]
        if not DURATION_MS[0] <= ms <= DURATION_MS[1]:
            problems.append(f"{e['id']}: duração {ms} ms fora de {DURATION_MS}")
        try:
            lufs, peak = measure(mp3)
        except (OSError, ValueError, subprocess.CalledProcessError) as error:
            problems.append(f"{e['id']}: não consegui medir o volume ({error})")
            continue
        if abs(lufs - LOUDNESS_TARGET) > LOUDNESS_TOLERANCE:
            problems.append(f"{e['id']}: volume {lufs:.1f} LUFS fora de {LOUDNESS_TARGET} ± {LOUDNESS_TOLERANCE}")
        if peak > TRUE_PEAK_MAX:
            problems.append(f"{e['id']}: pico {peak:.1f} dBFS acima de {TRUE_PEAK_MAX}")
        rows.append({"id": e["id"], "ms": ms, "lufs": lufs, "peak": peak})
    return problems, rows


def vt_hash(text: str) -> str:
    import generate_pack as gp  # import tardio: o gerador não precisa deste módulo
    return gp.speech_hash("sarah", VOICE_VERSION, gp.vt_clean(text))


def summarize(rows: list[dict]) -> str:
    if not rows:
        return "nenhuma fala medida"
    def span(key):
        values = [r[key] for r in rows]
        return f"mín {min(values):.1f} | mediana {statistics.median(values):.1f} | máx {max(values):.1f}"
    return (f"{len(rows)} falas medidas\n  duração (ms): {span('ms')}\n  volume (LUFS): {span('lufs')}\n  pico (dBFS): {span('peak')}")


def mark_ready(entries: list[dict], path: Path = BANK) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))
    ids = {e["id"] for e in entries}
    data["nomes"] = [{**e, "pronto": True} if e["id"] in ids else e for e in data["nomes"]]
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
    ap.add_argument("--report", type=Path, help="pasta onde gravar lista.tsv, lista.md e estimativa.md")
    ap.add_argument("--check-pack", type=Path, metavar="PASTA", help="confere o pacote gerado (ex.: out_pack/sarah/2): manifest, duração, volume")
    ap.add_argument("--mark-ready", action="store_true", help="com --check-pack: se tudo passar, grava `pronto=true` nas 98 falas")
    args = ap.parse_args(argv)
    if args.mark_ready and not args.check_pack:
        ap.error("--mark-ready só vale junto com --check-pack")
    families = read_families()
    entries = build(families)
    if args.check_pack:
        problems, rows = check_pack(args.check_pack, entries)
        print(summarize(rows))
        for problem in problems:
            print("PROBLEMA:", problem)
        if problems:
            print(f"\n{len(problems)} problema(s): nada foi marcado.")
            return 1
        if args.mark_ready:
            mark_ready(entries)
            print("\nOK: as 98 falas foram marcadas `pronto=true` no pt-BR.json.")
        else:
            print("\nOK. Rode de novo com --mark-ready para marcar `pronto=true`.")
        return 0
    lines = dict(families)
    if args.write:
        write_bank(entries)
    if args.report:
        args.report.mkdir(parents=True, exist_ok=True)
        (args.report / "lista.tsv").write_text(render_tsv(entries, lines), encoding="utf-8")
        md = ["# Lote 5 (#759): as falas com o nome das aberturas\n", "| id | texto | caracteres | linhas no livro |", "|---|---|---:|---:|"]
        md += [f"| {e['id']} | {e['texto']} | {len(vt.clean_for_speech(e['texto']))} | {lines[e['familia']]} |" for e in entries]
        (args.report / "lista.md").write_text("\n".join(md) + "\n", encoding="utf-8")
        (args.report / "estimativa.md").write_text(render_estimate(entries), encoding="utf-8")
    print(render_estimate(entries))
    return 0


if __name__ == "__main__":
    sys.exit(main())

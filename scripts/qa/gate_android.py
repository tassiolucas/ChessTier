"""Helper do gate-android.sh: monta o resultado.json (formato dos resultado.json do QA) e o resultado.md.

Uso: gate_android.py report <casos.tsv> <out-dir> [--sha S] [--box B] [--inicio ISO] [--fim ISO] [--apk-bytes N] [--carga L] [--duracao-s N]
casos.tsv: id<TAB>resultado<TAB>caso<TAB>evidencia<TAB>nota, resultado em ok | falha | nao_testado.
Saída: <out-dir>/resultado.json e <out-dir>/resultado.md; código 0 só se TODOS os casos forem ok (falha = 1; só nao_testado = 3).
O gate só aprova quando provou tudo: nao_testado (ex.: sem console do emulador para o shake) reprova com o motivo no `motivo_veredito`.
"""
import json
import os
import sys

RESULTADOS = ("ok", "falha", "nao_testado")


def read_casos(path):
    casos = []
    with open(path, encoding="utf-8") as f:
        for n, line in enumerate(f, 1):
            line = line.rstrip("\n")
            if not line.strip():
                continue
            cols = line.split("\t")
            cols += [""] * (5 - len(cols))
            cid, res, caso, evid, nota = cols[:5]
            if res not in RESULTADOS:
                raise ValueError(f"linha {n}: resultado inválido {res!r} (use {'|'.join(RESULTADOS)})")
            casos.append({"id": cid, "caso": caso, "resultado": res, "evidencia": evid, "nota": nota})
    return casos


def veredito(casos):
    """(veredito, motivo, código de saída)."""
    falhas = [c["id"] for c in casos if c["resultado"] == "falha"]
    nao = [c["id"] for c in casos if c["resultado"] == "nao_testado"]
    if not casos:
        return "reprovado", "nenhum caso rodou", 1
    if falhas:
        return "reprovado", "falhou: " + ", ".join(falhas) + ("; não testado: " + ", ".join(nao) if nao else ""), 1
    if nao:
        return "reprovado", "o gate não provou (nao_testado): " + ", ".join(nao), 3
    return "aprovado", "", 0


def build(casos, meta):
    v, motivo, _ = veredito(casos)
    out = {"sha": meta.get("sha", ""), "box": meta.get("box", ""), "inicio": meta.get("inicio", ""), "fim": meta.get("fim", ""),
           "duracao_s": meta.get("duracao_s", 0), "carga_host": meta.get("carga", ""), "apk_bytes": meta.get("apk_bytes", 0),
           "veredito": v, "motivo_veredito": motivo, "casos": casos}
    crash = next((c for c in casos if c["id"] == "GATE-logcat"), None)
    if crash:
        out["crash_anr_app"] = {"resultado": crash["resultado"], "nota": crash["nota"]}
    return out


def markdown(res):
    lines = [f"# Gate Android: {res['veredito']}", "",
             f"SHA `{res['sha'] or '?'}` · box {res['box'] or '?'} · {res['duracao_s']} s · carga do host {res['carga_host'] or '?'}", ""]
    if res["motivo_veredito"]:
        lines += [res["motivo_veredito"], ""]
    lines += ["| caso | resultado | evidência | nota |", "|---|---|---|---|"]
    for c in res["casos"]:
        cell = lambda s: (s or "").replace("|", "\\|").replace("\n", " ")
        lines.append(f"| {cell(c['id'])}: {cell(c['caso'])} | {c['resultado']} | {cell(c['evidencia'])} | {cell(c['nota'])} |")
    return "\n".join(lines) + "\n"


def main(argv):
    if len(argv) < 4 or argv[1] != "report":
        print(__doc__)
        return 2
    meta, rest = {}, argv[4:]
    keys = {"--sha": "sha", "--box": "box", "--inicio": "inicio", "--fim": "fim", "--carga": "carga"}
    ints = {"--apk-bytes": "apk_bytes", "--duracao-s": "duracao_s"}
    i = 0
    while i < len(rest):
        k = rest[i]
        if k in keys and i + 1 < len(rest):
            meta[keys[k]] = rest[i + 1]
        elif k in ints and i + 1 < len(rest):
            meta[ints[k]] = int(rest[i + 1]) if rest[i + 1].isdigit() else 0
        else:
            print(f"argumento desconhecido: {k}", file=sys.stderr)
            return 2
        i += 2
    casos = read_casos(argv[2])
    res = build(casos, meta)
    os.makedirs(argv[3], exist_ok=True)
    with open(os.path.join(argv[3], "resultado.json"), "w", encoding="utf-8") as f:
        json.dump(res, f, ensure_ascii=False, indent=1)
        f.write("\n")
    with open(os.path.join(argv[3], "resultado.md"), "w", encoding="utf-8") as f:
        f.write(markdown(res))
    return veredito(casos)[2]


if __name__ == "__main__":
    sys.exit(main(sys.argv))

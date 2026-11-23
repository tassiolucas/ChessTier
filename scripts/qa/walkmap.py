"""Helper of walk.sh: reads docs/qa/mapa-de-telas.json, validates it and renders the walk report.

Usage:
  walkmap.py validate <map> [repo-root]
  walkmap.py list <map> [only-id]            TSV: id dev manual fluxo expect(|-joined) espera(s, 0 = padrão) ref0
  walkmap.py report <map> <results.tsv> <out-dir> [repo-root]
results.tsv: id<TAB>status<TAB>note, status in OK FALHOU CRASH ANR MANUAL NAO-RODOU.
Uma tela OK cuja nota começa com "[ANR recuperado]" aparece no resumo (ANR do cold start registrado).
"""
import html
import json
import os
import shutil
import sys

FAIL = {"FALHOU", "CRASH", "ANR"}
RECOVERED = "[ANR recuperado]"  # nota de uma tela OK que tomou ANR no cold start e passou na 2ª tentativa


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def validate(m, root="."):
    errors, seen = [], set()
    for t in m["telas"]:
        i = t.get("id") or "?"
        if i in seen:
            errors.append(f"id repetido: {i}")
        seen.add(i)
        if t.get("aba") not in m["abas"]:
            errors.append(f"{i}: aba desconhecida {t.get('aba')!r}")
        if not t.get("manual") and not t.get("dev") and not t.get("passos"):
            errors.append(f"{i}: sem deeplink nem passos")
        for r in t.get("ref", []):
            if not os.path.isfile(os.path.join(root, r)):
                errors.append(f"{i}: print de referência não existe: {r}")
        if not t.get("manual") and not [e for e in t.get("expect", []) if e.strip() not in ("", "-")]:
            errors.append(f"{i}: tela não manual sem expect (qualquer tela passaria)")
        if not t.get("origem"):
            errors.append(f"{i}: sem issue/aprovação de origem")
    for aba in m["abas"]:
        if not any(t["aba"] == aba for t in m["telas"]):
            errors.append(f"aba sem nenhuma tela: {aba}")
    return errors


def rows(m, only=None):
    for t in m["telas"]:
        if only and t["id"] != only:
            continue
        yield [t["id"], t.get("dev") or "-", "1" if t.get("manual") else "0", "1" if t.get("fluxo") else "0",
               "|".join(t.get("expect", [])) or "-", str(t.get("espera", 0)), (t.get("ref") or ["-"])[0]]


def read_results(path):
    out = {}
    with open(path, encoding="utf-8") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if len(p) >= 2:
                out[p[0]] = (p[1], p[2] if len(p) > 2 else "")
    return out


def report(m, results, out, root="."):
    os.makedirs(os.path.join(out, "ref"), exist_ok=True)
    md = ["# Walk do regressivo", "", "| Tela | Aba | Resultado | Nota |", "|---|---|---|---|"]
    cards, counts, recovered = [], {}, []
    for t in m["telas"]:
        st, note = results.get(t["id"], ("NAO-RODOU", ""))
        counts[st] = counts.get(st, 0) + 1
        if st == "OK" and note.startswith(RECOVERED):
            recovered.append(t["id"])
        md.append(f"| {t['id']} | {t['aba']} | {st} | {note} |")
        refs = []
        for r in t.get("ref", [])[:1]:
            src = os.path.join(root, r)
            if os.path.isfile(src):
                dst = os.path.join("ref", t["id"] + os.path.splitext(r)[1])
                shutil.copyfile(src, os.path.join(out, dst))
                refs.append(dst)
        shot = os.path.join("shots", t["id"] + ".png")
        has_shot = os.path.isfile(os.path.join(out, shot))
        cls = "bad" if st in FAIL else ("skip" if st in {"MANUAL", "NAO-RODOU"} else "ok")
        cards.append(
            f"<section class='{cls}'><h2>{html.escape(t['nome'])} <small>{html.escape(t['aba'])} · {html.escape(st)}</small></h2>"
            f"<p>{html.escape(note)} <code>{html.escape(t.get('dev') or '-')}</code> · origem {html.escape(t.get('origem', ''))}</p>"
            "<div class='pair'>"
            + (f"<figure><img src='{shot}'><figcaption>agora</figcaption></figure>" if has_shot else "<figure>sem print</figure>")
            + (f"<figure><img src='{refs[0]}'><figcaption>referência aprovada</figcaption></figure>" if refs else "<figure>sem referência</figure>")
            + "</div></section>")
    summary = ", ".join(f"{k}: {v}" for k, v in sorted(counts.items()))
    if recovered:
        summary += f" | ANR no cold start recuperado na 2ª tentativa: {len(recovered)} ({', '.join(recovered)})"
    md.insert(1, f"\n{summary}\n")
    with open(os.path.join(out, "report.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(md) + "\n")
    with open(os.path.join(out, "report.html"), "w", encoding="utf-8") as f:
        f.write("<!doctype html><meta charset='utf-8'><title>Walk do regressivo</title><style>"
                "body{font:14px sans-serif;margin:16px}.pair{display:flex;gap:12px}img{max-height:480px}"
                "section{border-left:6px solid #2a2;padding-left:8px;margin:16px 0}.bad{border-color:#c22}.skip{border-color:#999}"
                "</style><h1>Walk do regressivo</h1><p>" + html.escape(summary) + "</p>" + "".join(cards))
    return counts


def main(argv):
    cmd, mp = argv[1], argv[2]
    m = load(mp)
    if cmd == "validate":
        errs = validate(m, argv[3] if len(argv) > 3 else ".")
        print("\n".join(errs))
        return 1 if errs else 0
    if cmd == "list":
        for r in rows(m, argv[3] if len(argv) > 3 else None):
            print("\t".join(r))
        return 0
    if cmd == "report":
        counts = report(m, read_results(argv[3]), argv[4], argv[5] if len(argv) > 5 else ".")
        return 1 if any(counts.get(k) for k in FAIL) else 0
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))

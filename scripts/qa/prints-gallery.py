#!/usr/bin/env python3
"""Galeria HTML do gate de prints: lê <dir>/data/*.json (escritos pelo teste) e grava <dir>/index.html.

Agrupa por tela e, dentro dela, por orientação (retrato / paisagem) e estado. Mostra o print atual, a golden e o diff
quando diferem, os defeitos de layout novos (vermelho) e os conhecidos (cinza). Uso: prints-gallery.py build/reports/prints
"""
import html
import json
import sys
from collections import defaultdict
from pathlib import Path

ORIENTATION = {"retrato": "Retrato", "retrato-fonte13": "Retrato · fonte 1,3", "paisagem": "Paisagem", "paisagem-fonte13": "Paisagem · fonte 1,3"}
ORDER = list(ORIENTATION)
TAB_ORDER = ["Início", "Jogo livre", "Lições", "Academia", "Colecionáveis"]


def img(src, label, w):
    return f'<figure><a href="{html.escape(src)}"><img loading="lazy" src="{html.escape(src)}" alt="{html.escape(label)}" style="max-width:{w}px"></a><figcaption>{html.escape(label)}</figcaption></figure>'


def golden_note(g):
    if not g:
        return ""
    cls = {"OK": "ok", "UPDATED": "ok"}.get(g["verdict"], "bad")
    return f'<span class="{cls}">golden: {html.escape(g["verdict"].lower())} · {html.escape(g["message"])}</span>'


def card(c, root):
    rel = f'{c["screen"]}/{c["state"]}-{c["viewport"]}'
    w = 260 if c["w"] < c["h"] else 420
    figs = [img(f"shots/{rel}.png", "atual", w)]
    if c.get("hasEnd"):
        figs.append(img(f"shots/{rel}-fim.png", "após rolar até o fim", w))
    for suffix, g in (("", c.get("golden")), ("-fim", c.get("goldenEnd"))):
        if g and g["verdict"] in ("DIFFERENT", "SIZE"):
            if (root / f"golden/{rel}{suffix}.png").exists():
                figs.append(img(f"golden/{rel}{suffix}.png", "golden aprovada" + (" (fim)" if suffix else ""), w))
            if (root / f"diff/{rel}{suffix}.png").exists():
                figs.append(img(f"diff/{rel}{suffix}.png", "diferença" + (" (fim)" if suffix else ""), w))
    notes = [golden_note(c.get("golden")), golden_note(c.get("goldenEnd"))]
    notes += [f'<span class="bad">✗ {html.escape(p)}</span>' for p in c["problems"]]
    notes += [f'<span class="known">conhecido: {html.escape(p)}</span>' for p in c["known"]]
    status = "reprovado" if c["failed"] else "ok"
    return (f'<article class="{status}"><h4>{html.escape(c["state"])} <small>{c["w"]}×{c["h"]}dp · fonte {c["font"]}</small></h4>'
            f'<div class="figs">{"".join(figs)}</div><div class="notes">{"<br>".join(n for n in notes if n)}</div></article>')


def main(root):
    root = Path(root)
    cases = [json.loads(p.read_text()) for p in sorted((root / "data").glob("*.json"))]
    by_screen = defaultdict(list)
    for c in cases:
        by_screen[(c["tab"], c["screen"])].append(c)
    tabs = sorted({t for t, _ in by_screen}, key=lambda t: TAB_ORDER.index(t) if t in TAB_ORDER else 99)
    failed = [c for c in cases if c["failed"]]
    out = ["<!doctype html><meta charset=utf-8><title>Prints do ChessTier</title><style>",
           "body{font:14px system-ui;margin:0;background:#f4efe6;color:#222}header{position:sticky;top:0;background:#fff;padding:10px 20px;border-bottom:1px solid #ccc;z-index:2}",
           "main{padding:10px 20px}h2{border-bottom:2px solid #bbb;margin-top:32px}h3{margin:24px 0 4px}h4{margin:8px 0}small{color:#666;font-weight:normal}",
           ".group{margin:4px 0 12px}.figs{display:flex;gap:10px;flex-wrap:wrap;align-items:flex-start}figure{margin:0}img{border:1px solid #999;background:#fff}",
           "figcaption{font-size:12px;color:#555}article{background:#fff;border-left:6px solid #3a3;padding:6px 10px;margin:6px 0;border-radius:4px}article.reprovado{border-color:#c22}",
           ".bad{color:#b00;font-weight:600}.ok{color:#272}.known{color:#777}.notes{font-size:13px;margin-top:4px}nav a{margin-right:12px}</style>",
           f"<header><b>Prints do ChessTier</b> — {len(cases)} prints, <span class=\"{'bad' if failed else 'ok'}\">{len(failed)} reprovados</span>",
           "<nav>" + "".join(f'<a href="#{html.escape(t)}">{html.escape(t)}</a>' for t in tabs) + "</nav></header><main>"]
    for tab in tabs:
        out.append(f'<h2 id="{html.escape(tab)}">{html.escape(tab)}</h2>')
        for (t, screen) in sorted(k for k in by_screen if k[0] == tab):
            group = by_screen[(t, screen)]
            bad = sum(c["failed"] for c in group)
            out.append(f'<h3 id="{html.escape(screen)}">{html.escape(screen)} {"<span class=bad>✗ " + str(bad) + "</span>" if bad else ""}</h3>')
            for vp in ORDER:
                items = sorted((c for c in group if c["viewport"] == vp), key=lambda c: c["state"])
                if items:
                    out.append(f'<section class="group"><b>{ORIENTATION[vp]}</b>' + "".join(card(c, root) for c in items) + "</section>")
    (root / "index.html").write_text("\n".join(out) + "</main>", encoding="utf-8")
    print(f"galeria: {root / 'index.html'} ({len(cases)} prints, {len(failed)} reprovados)")


if __name__ == "__main__":
    main(sys.argv[1])

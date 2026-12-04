#!/usr/bin/env python3 -I
"""Motor/rede do Stockfish no logcat (#839, AC-REV-01: a revisão depende da análise).

Uso:
  engine_check.py check <logcat.txt>          0 e `MOTOR OK: ...` se o analista subiu com as 2 redes; senão 1 e `MOTOR FALHOU: <motivo>`
  engine_check.py manifest <assets.json> <key>  imprime `<path> <size> <sha256>` da rede (engines) ou sai com 1
  engine_check.py pref <shared_prefs.xml|-> <wifi+mobile|wifi>  imprime o XML com assets.heavyMode.v1 ajustado

Linhas (tag ChessTier/Engine): `rede em cache|ausente|pronta|aguardando wifi|falhou ...`, `motor pronto <nome>`,
`analista pronto redes=N`, `analista sem rede: <motivo>`. Falha do motor de análise: tag ChessTier, `O motor de análise falhou`.
"""
import json
import re
import sys

PREF_KEY = "assets.heavyMode.v1"


def check(text):
    lines = [l for l in text.splitlines() if "ChessTier/Engine" in l]
    ready = [l for l in lines if re.search(r"analista pronto redes=(\d+)", l) and int(re.search(r"redes=(\d+)", l).group(1)) >= 2]
    if ready:
        # Subir não basta (AC-REV-01): a partida tem de ter sido analisada (`Análise d=<prof> ...`, StockfishAnalyst.analyse).
        if not any(re.search(r"Análise d=\d+", l) for l in text.splitlines()):
            return False, "analista pronto, mas nenhum lance analisado (sem 'Análise d=' no logcat)"
        return True, ready[-1].split(": ", 1)[-1].strip()
    for pat, why in ((r"analista sem rede", None), (r"rede falhou", None), (r"rede aguardando wifi", "modo só Wi-Fi e o emulador não conta como Wi-Fi sem tarifa"),
                     (r"rede ausente", "rede ainda não baixada")):
        hit = [l for l in lines if re.search(pat, l)]
        if hit:
            return False, (hit[-1].split(": ", 1)[-1].strip() + (f" ({why})" if why else ""))
    if any("O motor de análise falhou" in l for l in text.splitlines()):
        return False, "O motor de análise falhou (ver logcat)"
    return False, "nenhum sinal do analista no logcat (a análise não foi pedida ou o app não chegou ao motor)"


def manifest(data, key):
    e = json.loads(data).get("engines", {}).get(key)
    if not e:
        return None
    return f"{e['path']} {e['size']} {e['sha256']}"


def pref(xml, value):
    entry = f'    <string name="{PREF_KEY}">{value}</string>'
    xml = (xml or "").strip()
    if not xml:
        return f"<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n{entry}\n</map>\n"
    if re.search(rf'<string name="{re.escape(PREF_KEY)}">', xml):
        return re.sub(rf'(<string name="{re.escape(PREF_KEY)}">)[^<]*(</string>)', rf"\g<1>{value}\g<2>", xml) + "\n"
    if "<map />" in xml:
        return xml.replace("<map />", f"<map>\n{entry}\n</map>") + "\n"
    return xml.replace("</map>", f"{entry}\n</map>") + "\n"


def main(argv):
    if len(argv) >= 3 and argv[1] == "check":
        ok, msg = check(open(argv[2], errors="replace").read())
        print(("MOTOR OK: " if ok else "MOTOR FALHOU: ") + msg)
        return 0 if ok else 1
    if len(argv) == 4 and argv[1] == "manifest":
        r = manifest(open(argv[2]).read(), argv[3])
        if r is None:
            print(f"sem {argv[3]} no assets.json", file=sys.stderr)
            return 1
        print(r)
        return 0
    if len(argv) == 4 and argv[1] == "pref" and argv[3] in ("wifi+mobile", "wifi"):
        sys.stdout.write(pref("" if argv[2] == "-" else open(argv[2]).read(), argv[3]))
        return 0
    print(__doc__, file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))

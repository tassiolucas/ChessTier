#!/usr/bin/env python3 -I
"""Checagem do log ChessTier/Voice de um roteiro Maestro (livro de aceite, AC-VOZ-*, AC-REV-02).

Uso: voice_check.py <logcat.txt> "<token> <token=valor> ..."
O run-maestro.sh lê os tokens da linha `# voz: ...` do roteiro e chama este script com o logcat do roteiro.
Sai com 0 se todos os tokens passam; senão imprime uma linha `VOZ FALHOU: ...` por violação e sai com 1.

Formato do log (logcat -v time, tag ChessTier/Voice), definido em PackSpeechEngine/SpeechQueue/VoiceCoverage:
  fala owner=sarah ids=PARTIDA.inicio.3 motor=pack|tts|texto ... hasPack=true ... motivo=...
  play <id-do-clipe> <hash>
  miss <texto>
  balão sarah com áudio|sem áudio [ids] n/m      (com áudio: sai quando o áudio ACABA, não quando o balão aparece)
  balão sarah cortada [ids] n/m (cortadas k)
  balão sarah trocado antes de aparecer [ids]

Tokens:
  sem-tts-sarah                 nenhuma `fala owner=sarah ... motor=tts` (AC-VOZ-01/07)
  sem-miss                      nenhuma linha `miss` (AC-VOZ-04/07)
  sem-cortada                   nenhuma `balão ... cortada` (roteiro sem toque do usuário; AC-VOZ-05/REV-02)
  sem-cortada=PREFIXO           o mesmo, só para balões cujos ids começam por PREFIXO (ex.: REV; a saudação do mapa cortada ao abrir a revisão não conta)
  sem-descartada                nenhum `balão ... trocado antes de aparecer` da Sarah (AC-VOZ-08)
  sem-balao-sem-audio-sarah     nenhum `balão sarah sem áudio` (AC-VOZ-08)
  min-fala-sarah=N              ao menos N falas da Sarah (o roteiro de fato fez a Sarah falar)
  min-play=N                    ao menos N linhas `play`
  primeiras-pack=N              as N primeiras falas da Sarah têm motor=pack e um `play` antes da fala seguinte (AC-VOZ-04)
  primeira-fala-sem-tts         a primeira fala de qualquer dono não usa o TTS (AC-VOZ-11)
  primeira-fala-haspack         a primeira fala da Sarah já saiu com hasPack=true (AC-VOZ-06)
  fala-play-ms=N                cada fala da Sarah com motor=pack tem `play` em até N ms (4000 ms na primeira) (AC-VOZ-03)
  cortada-play-ms=N             todo `balão ... cortada` é seguido de um `play` em até N ms (avançar corta e a próxima toca; AC-VOZ-05)
  cortada-por=CAUSA             ao menos uma `balão ... cortada ... por: CAUSA` (hífen vale por espaço: erro-grave; AC-VOZ-13, o alerta cortou a fala de rotina)
  cortadas-so-por=CAUSA         toda `cortada` é por CAUSA e nenhuma por outra (sem toque no roteiro; AC-VOZ-13: só o erro grave corta)
  min-cortada=N                 ao menos N cortadas (o toque do usuário de fato cortou a fala)
  toque-corte-ms=N              todo `tempo toque` é seguido de `tempo espera` (ou `corte`, se não havia espera) em até N ms: o que o app controla (AC-VOZ-05/14).
                                posicao/pedido/fala/play (animação, rede, disco, emulador lento) saem só como `VOZ INFO`, nunca reprovam
  toque-em-fala                 cada `tempo toque` pegou uma fala EM CURSO (um `play` sem fim/corte do balão antes do toque). Sem isso o roteiro é inconclusivo, não regressão
  ordem=a,b,c                   os `play` cujo id começa por a, b e c aparecem nessa ordem, um de cada, em sequência (AC-REV-02)
  ordem-balao=a,b               os balões concluídos (`balão sarah com áudio|sem áudio [ids]`) de a e b saem nessa ordem, sem balão cortado entre eles; vale sem clipe em disco (AC-VOZ-13)
  fala-id=a,b,c                 cada id (exato, ex.: NOME.27) aparece em alguma `fala owner=sarah ids=...`, um após o outro nessa ordem no log: a Sarah disse o nome de cada abertura (AC-VOZ-07)
  mudo-sem-play                 há `motivo=mudo` e nenhum `play` depois da primeira dessas linhas (AC-VOZ-12)
"""
import re
import sys
from datetime import datetime

LINE = re.compile(r"^(\d\d-\d\d \d\d:\d\d:\d\d\.\d{3})\s+\w/ChessTier/Voice\(\s*\d+\):\s*(.*)$")
FIRST_FALA_MS = 4000


def parse(text):
    """[(epoch_ms, msg)] só das linhas da tag ChessTier/Voice, na ordem do arquivo."""
    out = []
    for raw in text.splitlines():
        m = LINE.match(raw.strip())
        if m:
            out.append((datetime.strptime("2000-" + m.group(1), "%Y-%m-%d %H:%M:%S.%f").timestamp() * 1000, m.group(2)))
    return out


def field(msg, key):
    m = re.search(r"\b" + key + r"=(\S+)", msg)
    return m.group(1) if m else None


def check(text, tokens, info=None):
    info = [] if info is None else info
    ev = parse(text)
    falas = [(i, t, m) for i, (t, m) in enumerate(ev) if m.startswith("fala ")]
    sarah = [(i, t, m) for i, t, m in falas if field(m, "owner") == "sarah"]
    plays = [(i, t, m) for i, (t, m) in enumerate(ev) if m.startswith("play ")]
    cortadas = [(i, t, m) for i, (t, m) in enumerate(ev) if m.startswith("balão ") and " cortada " in m]
    fails = []

    def next_play_after(idx, until=None):
        return next(((i, t, m) for i, t, m in plays if i > idx and (until is None or i < until)), None)

    for tok in tokens:
        name, _, val = tok.partition("=")
        if name == "sem-tts-sarah":
            for _, _, m in sarah:
                if field(m, "motor") == "tts":
                    fails.append(f"{tok}: fala da Sarah pelo TTS: {m[:140]}")
        elif name == "sem-miss":
            fails += [f"{tok}: {m[:140]}" for _, (_, m) in enumerate(ev) if m.startswith("miss ")]
        elif name == "sem-cortada":
            fails += [f"{tok}: {m[:140]}" for _, _, m in cortadas if not val or any(i.startswith(val) for i in re.split(r"[,\s]+", (re.search(r"\[([^\]]*)\]", m) or [None, ""])[1]))]
        elif name == "sem-descartada":
            fails += [f"{tok}: {m[:140]}" for _, m in ev if m.startswith("balão sarah trocado antes de aparecer")]
        elif name == "sem-balao-sem-audio-sarah":
            fails += [f"{tok}: {m[:140]}" for _, m in ev if m.startswith("balão sarah sem áudio")]
        elif name == "min-fala-sarah":
            if len(sarah) < int(val):
                fails.append(f"{tok}: só {len(sarah)} fala(s) da Sarah no log")
        elif name == "min-play":
            if len(plays) < int(val):
                fails.append(f"{tok}: só {len(plays)} linha(s) play")
        elif name == "primeiras-pack":
            n = int(val)
            if len(sarah) < n:
                fails.append(f"{tok}: só {len(sarah)} fala(s) da Sarah (precisa de {n})")
            for k, (i, _, m) in enumerate(sarah[:n]):
                nxt = sarah[k + 1][0] if k + 1 < len(sarah) else None
                if field(m, "motor") != "pack":
                    fails.append(f"{tok}: fala {k + 1} da Sarah sem motor=pack: {m[:140]}")
                elif next_play_after(i, nxt) is None:
                    fails.append(f"{tok}: fala {k + 1} da Sarah sem play: {m[:140]}")
        elif name == "primeira-fala-sem-tts":
            if not falas:
                fails.append(f"{tok}: nenhuma fala no log")
            elif field(falas[0][2], "motor") == "tts":
                fails.append(f"{tok}: primeira fala pelo TTS: {falas[0][2][:140]}")
        elif name == "primeira-fala-haspack":
            if not sarah:
                fails.append(f"{tok}: nenhuma fala da Sarah no log")
            elif field(sarah[0][2], "hasPack") != "true":
                fails.append(f"{tok}: primeira fala da Sarah sem hasPack=true: {sarah[0][2][:140]}")
        elif name == "fala-play-ms":
            limit = int(val)
            for k, (i, t, m) in enumerate(sarah):
                if field(m, "motor") != "pack":
                    continue
                p = next_play_after(i, sarah[k + 1][0] if k + 1 < len(sarah) else None)
                lim = max(limit, FIRST_FALA_MS) if k == 0 else limit
                if p is None:
                    fails.append(f"{tok}: fala sem play: {m[:140]}")
                elif p[1] - t > lim:
                    fails.append(f"{tok}: play {p[1] - t:.0f} ms depois da fala (limite {lim}): {m[:100]}")
        elif name == "cortada-play-ms":
            limit = int(val)
            for i, t, m in cortadas:
                p = next_play_after(i)
                if p is None or p[1] - t > limit:
                    fails.append(f"{tok}: cortada sem play seguinte em {limit} ms: {m[:120]}")
        elif name == "min-cortada":
            if len(cortadas) < int(val):
                fails.append(f"{tok}: só {len(cortadas)} cortada(s): o toque não cortou a fala")
        elif name == "toque-corte-ms":
            limit = int(val)
            toques = [i for i, (_, m) in enumerate(ev) if m.startswith("tempo toque ")]
            if not toques:
                fails.append(f"{tok}: nenhum `tempo toque` no log (o app não registrou o toque)")
            for k, i in enumerate(toques):
                end = toques[k + 1] if k + 1 < len(toques) else len(ev)
                stages = {}
                for _, m in ev[i + 1:end]:
                    mm = re.match(r"tempo (\w+) acao=\S+ dt=(-?\d+)", m)
                    if mm:
                        stages.setdefault(mm.group(1), int(mm.group(2)))
                wait = stages.get("espera", stages.get("corte"))
                if wait is None:
                    fails.append(f"{tok}: toque {k + 1} sem fim da espera/corte no log")
                elif wait > limit:
                    fails.append(f"{tok}: toque {k + 1}: {wait} ms até o corte (limite {limit} ms)")
                rest = " ".join(f"{n}={stages[n]}ms" for n in ("posicao", "pedido", "fala", "play") if n in stages)
                info.append(f"toque {k + 1}: toque→corte {wait} ms (controlado pelo app); depois, só informativo: {rest or 'sem etapas'}")
        elif name == "toque-em-fala":
            for k, i in enumerate(j for j, (_, m) in enumerate(ev) if m.startswith("tempo toque ")):
                prev = [j for j in range(i) if ev[j][1].startswith("play ")]
                if not prev:
                    fails.append(f"{tok}: toque {k + 1} sem nenhum play antes: a fala ainda não tinha começado (roteiro inconclusivo)")
                    continue
                ended = [j for j in range(prev[-1], i) if re.match(r"balão \S+ (com áudio|sem áudio|cortada) ", ev[j][1])]
                if ended:
                    fails.append(f"{tok}: toque {k + 1} depois do fim da fala ({ev[ended[0]][1][:80]}): nada para cortar (roteiro inconclusivo)")
        elif name == "cortada-por":
            cause = val.replace("-", " ")
            if not any(m.endswith(" por: " + cause) for _, _, m in cortadas):
                fails.append(f"{tok}: nenhuma cortada por '{cause}' (o alerta não cortou a fala de rotina)")
        elif name == "cortadas-so-por":
            cause = val.replace("-", " ")
            fails += [f"{tok}: cortada por outro motivo: {m[:140]}" for _, _, m in cortadas if not m.endswith(" por: " + cause)]
        elif name == "ordem":
            want = val.split(",")
            ids = [m.split()[1] for _, _, m in plays if len(m.split()) > 1]
            heads = [next((w for w in want if i.startswith(w)), None) for i in ids]
            seq = [h for h in heads if h]
            ok = any(seq[s:s + len(want)] == want for s in range(len(seq) - len(want) + 1))
            if not ok:
                fails.append(f"{tok}: plays na ordem {seq or 'nenhum dessas falas'}; esperado {want} em sequência")
        elif name == "ordem-balao":
            want = val.split(",")
            done = [(re.search(r"\[([^\]]*)\]", m) or [None, ""])[1] for _, m in ev if re.match(r"balão \S+ (com|sem) áudio ", m)]
            heads = [next((w for w in want if any(i.startswith(w) for i in re.split(r"[,\s+]+", ids))), None) for ids in done]
            seq = [h for h in heads if h]
            if not any(seq[s:s + len(want)] == want for s in range(len(seq) - len(want) + 1)):
                fails.append(f"{tok}: balões concluídos na ordem {seq or 'nenhum dessas falas'}; esperado {want} em sequência")
        elif name == "fala-id":
            said = [i for _, _, m in sarah for i in (field(m, "ids") or "").split("+")]
            pos = 0
            for want in val.split(","):
                nxt = next((k for k in range(pos, len(said)) if said[k] == want), None)
                if nxt is None:
                    fails.append(f"{tok}: a Sarah não disse {want} (depois das anteriores); falas dela: {said or 'nenhuma'}")
                    break
                pos = nxt + 1
        elif name == "mudo-sem-play":
            first = next((i for i, (_, m) in enumerate(ev) if m.startswith("fala ") and "motivo=mudo" in m), None)
            if first is None:
                fails.append(f"{tok}: nenhuma fala com motivo=mudo (a voz não ficou desligada)")
            else:
                fails += [f"{tok}: play depois de desligar a voz: {m[:120]}" for i, _, m in plays if i > first]
        else:
            fails.append(f"token desconhecido: {tok}")
    return fails


def tokens_of_script(path):
    """Tokens da linha `# voz: ...` do roteiro."""
    for line in open(path, encoding="utf-8"):
        m = re.match(r"^#\s*voz:\s*(.*)$", line.strip())
        if m:
            return m.group(1).split()
    return []


def main(argv):
    if len(argv) != 3:
        print(__doc__)
        return 2
    info = []
    fails = check(open(argv[1], encoding="utf-8", errors="replace").read(), argv[2].split(), info)
    for i in info:
        print("VOZ INFO: " + i)
    for f in fails:
        print("VOZ FALHOU: " + f)
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))

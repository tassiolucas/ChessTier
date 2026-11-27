#!/usr/bin/env python3
"""Passo 2 da gravação das partidas de ouro (#575): analisa cada posição de positions.tsv com o Stockfish e grava games.json.

Uso: record.py <positions.tsv> <stockfish> <saida games.json> [jogadores]
  positions.tsv vem de `GOLDEN_PREPARE=... ./gradlew :shared:jvmTest --tests 'app.chesstier.GoldenGamesPrepare'`.
Stockfish 17.1, 350 ms, 3 linhas (a mesma configuração do Anexo C da spec). Avaliações em centipeões do ponto de vista das brancas.
Partidas: exportadas do Lichess (bot maia1, termos CC0); sem nome de jogador.
"""
import json, re, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

MAIA_WHITE = {"L97oJWw4": False, "RTKlY8qY": True, "48pqG1UH": True}  # o jogador é o lado que não é o bot
MOVETIME_MS, MULTIPV, WORKERS = 350, 3, 6


class Engine:
    def __init__(self, path):
        self.p = subprocess.Popen([path], stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True, bufsize=1)
        self.send("uci"); self.wait("uciok")
        self.send(f"setoption name MultiPV value {MULTIPV}"); self.send("isready"); self.wait("readyok")

    def send(self, s): self.p.stdin.write(s + "\n"); self.p.stdin.flush()

    def wait(self, token):
        for line in self.p.stdout:
            if line.startswith(token): return

    def analyse(self, fen):
        self.send(f"position fen {fen}"); self.send(f"go movetime {MOVETIME_MS}")
        best = {}
        for line in self.p.stdout:
            if line.startswith("bestmove"): break
            m = re.search(r"depth (\d+) .*multipv (\d+) score (cp|mate) (-?\d+).* pv (.*)", line)
            if m: best[int(m.group(2))] = (int(m.group(1)), m.group(3), int(m.group(4)), m.group(5).split())
        white = fen.split()[1] == "w"
        out = []
        for k in sorted(best):
            depth, kind, val, pv = best[k]
            val = val if white else -val
            out.append({"c": val if kind == "cp" else None, "m": val if kind == "mate" else None, "pv": " ".join(pv[:6])})
        return out


def key(fen): return " ".join(fen.split()[:4])


def main(positions, stockfish, dest):
    games, fens = [], []
    for line in open(positions):
        kind, gid, rest = line.rstrip("\n").split("\t")
        if kind == "GAME": games.append({"id": gid, "playerWhite": not MAIA_WHITE[gid], "moves": rest})
        else: fens.append(rest)
    fens = sorted(set(fens))
    chunks = [fens[i::WORKERS] for i in range(WORKERS)]

    def work(chunk):
        e = Engine(stockfish)
        return {key(f): e.analyse(f) for f in chunk}

    pos = {}
    with ThreadPoolExecutor(WORKERS) as ex:
        for part in ex.map(work, chunks): pos.update(part)
    json.dump({"engine": "Stockfish 17.1", "movetimeMs": MOVETIME_MS, "multiPv": MULTIPV, "games": games, "positions": pos},
              open(dest, "w"), separators=(",", ":"), sort_keys=True)


if __name__ == "__main__":
    main(*sys.argv[1:4])

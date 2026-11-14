"""Checks with a UCI engine (Stockfish) that a puzzle solution ends in mate or a decisive advantage."""
import re
import subprocess

DECISIVE_CP = 300  # pawns*100 the solver must be ahead by when the solution ends without mate


def parse_score(info_line):
    """Returns ('cp'|'mate', value) from a UCI `info ... score ...` line, or None."""
    m = re.search(r"\bscore (cp|mate) (-?\d+)", info_line)
    return (m.group(1), int(m.group(2))) if m else None


def is_decisive(score):
    """`score` is from the point of view of the side to move AFTER the solution (the opponent)."""
    if score is None:
        return False
    kind, value = score
    return value <= 0 if kind == "mate" else value <= -DECISIVE_CP


class Engine:
    """Minimal UCI driver: one Stockfish process, fixed depth."""

    def __init__(self, path, depth=12):
        self.depth = depth
        self.proc = subprocess.Popen([path], stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True, bufsize=1)
        self._send("uci")
        self._read_until("uciok")
        self._send("setoption name Threads value 1")
        self._send("setoption name Hash value 16")
        self._send("isready")
        self._read_until("readyok")

    def _send(self, line):
        self.proc.stdin.write(line + "\n")
        self.proc.stdin.flush()

    def _read_until(self, prefix):
        lines = []
        for line in self.proc.stdout:
            lines.append(line.strip())
            if line.startswith(prefix):
                return lines
        raise RuntimeError(f"engine ended before '{prefix}'")

    def score_after(self, fen, moves):
        """Score for the side to move once `moves` (UCI, space separated) are played from `fen`."""
        self._send(f"position fen {fen} moves {moves}")
        self._send(f"go depth {self.depth}")
        score = None
        for line in self._read_until("bestmove"):
            score = parse_score(line) or score
        return score

    def close(self):
        self._send("quit")
        self.proc.wait(timeout=5)


def solution_is_decisive(engine, fen, moves):
    """True if after the whole solution the solver (who moves last) is mating or clearly winning."""
    if len(moves.split()) % 2 == 1:  # the solver must play the last move
        return False
    return is_decisive(engine.score_after(fen, moves))

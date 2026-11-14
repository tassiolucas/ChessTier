"""Checks with a UCI engine (Stockfish) that a puzzle solution ends in mate or a decisive advantage."""
import hashlib
import re
import subprocess
import sys

# Pinned engine: the score depends on the exact binary, so the script refuses any other one.
STOCKFISH_VERSION = "Stockfish 19"
STOCKFISH_URL = "https://github.com/official-stockfish/Stockfish/releases/download/sf_19/stockfish-linux-x86-64-universal.tar.gz"
STOCKFISH_ARCHIVE_SHA256 = "9defc0d4e55d49c65a6d042f3e571a39fcea499ade6dbe741b53b8c65e03611f"  # the .tar.gz, 81388977 bytes
STOCKFISH_BINARY_SHA256 = "0f83d24cc46d2c66c60f16001af5444873bc112b7d028594513426894c12da19"  # stockfish/stockfish-linux-x86-64-universal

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


def require_pinned_binary(path):
    """Aborts unless `path` is exactly the pinned Stockfish binary."""
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    if h.hexdigest() != STOCKFISH_BINARY_SHA256:
        sys.exit(f"{path} is not the pinned {STOCKFISH_VERSION} binary (SHA-256 {h.hexdigest()}, expected "
                 f"{STOCKFISH_BINARY_SHA256}); download {STOCKFISH_URL}, check the archive SHA-256 "
                 f"{STOCKFISH_ARCHIVE_SHA256} and extract the binary")


class Engine:
    """Minimal UCI driver: one Stockfish process, fixed depth, Threads=1, Hash=16 MB, clean state per position."""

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
        """Score for the side to move once `moves` (UCI, space separated) are played from `fen`.
        `ucinewgame` clears hash and history first, so the result never depends on earlier positions."""
        self._send("ucinewgame")
        self._send("isready")
        self._read_until("readyok")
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

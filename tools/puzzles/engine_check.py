"""Checks with a UCI engine (Stockfish) that a puzzle solution ends in mate or a decisive advantage."""

DECISIVE_CP = 300  # pawns*100 the solver must be ahead by when the solution ends without mate


def parse_score(info_line):
    """Returns ('cp'|'mate', value) from a UCI `info ... score ...` line, or None."""
    return None


def is_decisive(score):
    """`score` is from the point of view of the side to move AFTER the solution (the opponent)."""
    return False

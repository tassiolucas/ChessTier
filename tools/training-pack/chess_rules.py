"""Minimal chess rules (stdlib only): FEN, legal moves and SAN. Enough to prove a pack line is playable.

Squares are 0..63 with a1 = 0 and h8 = 63. Pieces are 'PNBRQK' (white) and 'pnbrqk' (black).
"""
from __future__ import annotations

import re
from typing import Optional

START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
KNIGHT = [(1, 2), (2, 1), (2, -1), (1, -2), (-1, -2), (-2, -1), (-2, 1), (-1, 2)]
KING = [(1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1)]
ROOK = [(1, 0), (-1, 0), (0, 1), (0, -1)]
BISHOP = [(1, 1), (1, -1), (-1, 1), (-1, -1)]
SUFFIX = re.compile(r"[+#!?]+$")


def sq_name(sq: int) -> str:
    return "abcdefgh"[sq % 8] + str(sq // 8 + 1)


def _square(name: str) -> int:
    return "abcdefgh".index(name[0]) + 8 * (int(name[1]) - 1)


def _color(piece: str) -> str:
    return "w" if piece.isupper() else "b"


def fen_problems(fen: object) -> list[str]:
    """Why a FEN is not a playable position; empty means valid."""
    if not isinstance(fen, str) or not fen.strip():
        return ["FEN is empty"]
    parts = fen.split()
    if len(parts) not in (4, 6):
        return [f"FEN needs 4 or 6 fields, found {len(parts)}"]
    out: list[str] = []
    rows = parts[0].split("/")
    if len(rows) != 8:
        return ["FEN needs 8 ranks"]
    for row in rows:
        width = 0
        for ch in row:
            if ch.isdigit() and ch not in "09":
                width += int(ch)
            elif ch in "PNBRQKpnbrqk":
                width += 1
            else:
                return [f"FEN has an invalid character '{ch}'"]
        if width != 8:
            return [f"FEN rank '{row}' does not have 8 squares"]
    flat = "".join(rows)
    if flat.count("K") != 1 or flat.count("k") != 1:
        out.append("FEN needs exactly one king per side")
    if any(ch in "Pp" for ch in rows[0] + rows[7]):
        out.append("FEN has a pawn on the first or last rank")
    if parts[1] not in ("w", "b"):
        out.append("FEN side to move must be w or b")
    if parts[2] != "-" and not re.fullmatch(r"K?Q?k?q?", parts[2]):
        out.append("FEN castling field is invalid")
    if parts[3] != "-" and not re.fullmatch(r"[a-h][36]", parts[3]):
        out.append("FEN en passant square is invalid")
    if not out:
        board = Board.from_fen(fen)
        other = "b" if board.turn == "w" else "w"
        if board.in_check(other):
            out.append("FEN has the side that is not to move in check")
    return out


class Board:
    def __init__(self, squares: list, turn: str, castling: str, ep: Optional[int]):
        self.sq, self.turn, self.castling, self.ep = squares, turn, castling, ep

    @classmethod
    def from_fen(cls, fen: str) -> "Board":
        parts = fen.split()
        squares = [""] * 64
        for r, row in enumerate(parts[0].split("/")):
            f = 0
            for ch in row:
                if ch.isdigit():
                    f += int(ch)
                else:
                    squares[(7 - r) * 8 + f] = ch
                    f += 1
        castling = "" if parts[2] == "-" else parts[2]
        return cls(squares, parts[1], castling, None if parts[3] == "-" else _square(parts[3]))

    def copy(self) -> "Board":
        return Board(self.sq[:], self.turn, self.castling, self.ep)

    # ---- attacks and check
    def attacked(self, target: int, by: str) -> bool:
        tf, tr = target % 8, target // 8
        pawn = "P" if by == "w" else "p"
        pr = tr - 1 if by == "w" else tr + 1
        for df in (-1, 1):
            if 0 <= pr < 8 and 0 <= tf + df < 8 and self.sq[pr * 8 + tf + df] == pawn:
                return True
        for pieces, deltas in (("N", KNIGHT), ("K", KING)):
            piece = pieces if by == "w" else pieces.lower()
            for df, dr in deltas:
                f, r = tf + df, tr + dr
                if 0 <= f < 8 and 0 <= r < 8 and self.sq[r * 8 + f] == piece:
                    return True
        for deltas, sliders in ((ROOK, "RQ"), (BISHOP, "BQ")):
            sliders = sliders if by == "w" else sliders.lower()
            for df, dr in deltas:
                f, r = tf + df, tr + dr
                while 0 <= f < 8 and 0 <= r < 8:
                    p = self.sq[r * 8 + f]
                    if p:
                        if p in sliders:
                            return True
                        break
                    f, r = f + df, r + dr
        return False

    def king_square(self, color: str) -> int:
        return self.sq.index("K" if color == "w" else "k")

    def in_check(self, color: str) -> bool:
        return self.attacked(self.king_square(color), "b" if color == "w" else "w")

    # ---- move generation: (from, to, promotion, kind) with kind in "", "ep", "castle"
    def _pseudo(self) -> list:
        me, foe = self.turn, "b" if self.turn == "w" else "w"
        out = []
        for frm, piece in enumerate(self.sq):
            if not piece or _color(piece) != me:
                continue
            f, r, kind = frm % 8, frm // 8, piece.upper()
            if kind == "P":
                step, start, last = (1, 1, 7) if me == "w" else (-1, 6, 0)
                to_r = r + step
                if 0 <= to_r < 8 and not self.sq[to_r * 8 + f]:
                    self._pawn_to(out, frm, to_r * 8 + f, last)
                    if r == start and not self.sq[(r + 2 * step) * 8 + f]:
                        out.append((frm, (r + 2 * step) * 8 + f, "", ""))
                for df in (-1, 1):
                    if 0 <= f + df < 8 and 0 <= to_r < 8:
                        to = to_r * 8 + f + df
                        target = self.sq[to]
                        if target and _color(target) == foe:
                            self._pawn_to(out, frm, to, last)
                        elif to == self.ep and not target:
                            out.append((frm, to, "", "ep"))
            elif kind in "NK":
                for df, dr in (KNIGHT if kind == "N" else KING):
                    nf, nr = f + df, r + dr
                    if 0 <= nf < 8 and 0 <= nr < 8:
                        target = self.sq[nr * 8 + nf]
                        if not target or _color(target) == foe:
                            out.append((frm, nr * 8 + nf, "", ""))
                if kind == "K":
                    self._castles(out, frm)
            else:
                deltas = ROOK if kind == "R" else BISHOP if kind == "B" else ROOK + BISHOP
                for df, dr in deltas:
                    nf, nr = f + df, r + dr
                    while 0 <= nf < 8 and 0 <= nr < 8:
                        target = self.sq[nr * 8 + nf]
                        if target and _color(target) == me:
                            break
                        out.append((frm, nr * 8 + nf, "", ""))
                        if target:
                            break
                        nf, nr = nf + df, nr + dr
        return out

    @staticmethod
    def _pawn_to(out: list, frm: int, to: int, last: int) -> None:
        if to // 8 == last:
            out.extend((frm, to, p, "") for p in "QRBN")
        else:
            out.append((frm, to, "", ""))

    def _castles(self, out: list, king: int) -> None:
        me, foe = self.turn, "b" if self.turn == "w" else "w"
        home = 4 if me == "w" else 60
        if king != home or self.attacked(home, foe):
            return
        rook = "R" if me == "w" else "r"
        for right, rook_sq, between, path in (("K" if me == "w" else "k", home + 3, (home + 1, home + 2), (home + 1, home + 2)),
                                              ("Q" if me == "w" else "q", home - 4, (home - 1, home - 2, home - 3), (home - 1, home - 2))):
            if right in self.castling and self.sq[rook_sq] == rook and not any(self.sq[s] for s in between) \
                    and not any(self.attacked(s, foe) for s in path):
                out.append((home, path[1], "", "castle"))

    def apply(self, move: tuple) -> "Board":
        frm, to, promo, kind = move
        nb = self.copy()
        piece = nb.sq[frm]
        nb.sq[to], nb.sq[frm] = (promo if self.turn == "w" else promo.lower()) if promo else piece, ""
        if kind == "ep":
            nb.sq[to - 8 if self.turn == "w" else to + 8] = ""
        if kind == "castle":
            rook_from, rook_to = (to + 1, to - 1) if to > frm else (to - 2, to + 1)
            nb.sq[rook_to], nb.sq[rook_from] = nb.sq[rook_from], ""
        nb.ep = (frm + to) // 2 if piece.upper() == "P" and abs(to - frm) == 16 else None
        lost = "".join({4: "KQ", 60: "kq", 0: "Q", 7: "K", 56: "q", 63: "k"}.get(s, "") for s in (frm, to))
        nb.castling = "".join(c for c in nb.castling if c not in lost)
        nb.turn = "b" if self.turn == "w" else "w"
        return nb

    def legal_moves(self) -> list:
        return [m for m in self._pseudo() if not self.apply(m).in_check(self.turn)]

    # ---- SAN
    def san(self, move: tuple, legal: Optional[list] = None) -> str:
        frm, to, promo, kind = move
        piece = self.sq[frm].upper()
        if kind == "castle":
            text = "O-O" if to > frm else "O-O-O"
        else:
            capture = bool(self.sq[to]) or kind == "ep"
            if piece == "P":
                text = (sq_name(frm)[0] + "x" if capture else "") + sq_name(to) + ("=" + promo if promo else "")
            else:
                rivals = [m for m in (legal or self.legal_moves()) if m[1] == to and m[0] != frm and self.sq[m[0]] == self.sq[frm]]
                tag = ""
                if rivals:
                    if all(m[0] % 8 != frm % 8 for m in rivals):
                        tag = sq_name(frm)[0]
                    elif all(m[0] // 8 != frm // 8 for m in rivals):
                        tag = sq_name(frm)[1]
                    else:
                        tag = sq_name(frm)
                text = piece + tag + ("x" if capture else "") + sq_name(to)
        after = self.apply(move)
        if after.in_check(after.turn):
            text += "#" if not after.legal_moves() else "+"
        return text

    def parse_san(self, san: str) -> Optional[tuple]:
        """The legal move written as [san] (check marks and '0-0' spelling tolerated), or None."""
        wanted = SUFFIX.sub("", san.strip()).replace("0", "O").replace("=", "")
        legal = self.legal_moves()
        for move in legal:
            if SUFFIX.sub("", self.san(move, legal)).replace("=", "") == wanted:
                return move
        return None

    def play_san(self, san: str) -> bool:
        move = self.parse_san(san)
        if move is None:
            return False
        nb = self.apply(move)
        self.sq, self.turn, self.castling, self.ep = nb.sq, nb.turn, nb.castling, nb.ep
        return True

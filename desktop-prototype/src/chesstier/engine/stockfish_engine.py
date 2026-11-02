"""Motor Stockfish com força ajustável (UCI_Elo / Skill Level)."""

from __future__ import annotations

import asyncio
import os
from dataclasses import dataclass

import chess
import chess.engine


@dataclass
class EngineSettings:
    elo: int = 1200
    skill_level: int = 5
    depth: int | None = None
    movetime_ms: int = 800


class StockfishEngine:
    def __init__(self, binary_path: str | None = None) -> None:
        path = binary_path or os.environ.get("STOCKFISH_PATH", "stockfish")
        self._path = path
        self._engine: chess.engine.SimpleEngine | None = None
        self.settings = EngineSettings()

    async def start(self) -> None:
        if self._engine:
            return
        transport = chess.engine.SimpleEngine.popen_uci(self._path)
        self._engine = transport
        self._apply_options()

    async def stop(self) -> None:
        if self._engine:
            self._engine.quit()
            self._engine = None

    def configure(self, settings: EngineSettings) -> None:
        self.settings = settings
        self._apply_options()

    def _apply_options(self) -> None:
        if not self._engine:
            return
        eng = self._engine
        eng.configure(
            {
                "UCI_LimitStrength": True,
                "UCI_Elo": max(1320, min(3190, self.settings.elo)),
                "Skill Level": max(0, min(20, self.settings.skill_level)),
            }
        )

    async def best_move(self, board: chess.Board) -> chess.Move:
        if not self._engine:
            raise RuntimeError("Motor não iniciado")

        def _play() -> chess.Move:
            limit = (
                chess.engine.Limit(depth=self.settings.depth)
                if self.settings.depth
                else chess.engine.Limit(time=self.settings.movetime_ms / 1000)
            )
            result = self._engine.play(board, limit)
            if result.move is None:
                raise RuntimeError("Stockfish não retornou jogada")
            return result.move

        return await asyncio.to_thread(_play)

    async def analyse(self, board: chess.Board, depth: int = 14) -> dict:
        if not self._engine:
            raise RuntimeError("Motor não iniciado")

        def _analyse() -> dict:
            info = self._engine.analyse(board, chess.engine.Limit(depth=depth))
            score = info.get("score")
            pv = info.get("pv", [])
            return {
                "score_cp": score.white().score(mate_score=10000) if score else None,
                "pv_uci": [m.uci() for m in pv[:6]],
            }

        return await asyncio.to_thread(_analyse)

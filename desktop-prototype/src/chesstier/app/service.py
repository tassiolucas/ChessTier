"""Orquestração: tabuleiro, jogo, motor, coach e diário."""

from __future__ import annotations

import asyncio
import logging
from typing import Any

from chesstier.board.base import ChessnutBoard
from chesstier.board.bleak_board import BleakChessnutBoard
from chesstier.board.mock_board import MockChessnutBoard
from chesstier.coach.journal import ProgressJournal
from chesstier.coach.provider import CoachService
from chesstier.config import settings
from chesstier.engine.stockfish_engine import EngineSettings, StockfishEngine
from chesstier.game.loop import GameEvent, GameLoop, Side

logger = logging.getLogger(__name__)


class TrainingApp:
    def __init__(self) -> None:
        self.board: ChessnutBoard = self._create_board()
        self.engine = StockfishEngine(binary_path=settings.stockfish_path)
        self.journal = ProgressJournal(f"{settings.data_dir}/progress.db")
        self.coach = CoachService()
        self.game: GameLoop | None = None
        self.events: asyncio.Queue[GameEvent] = asyncio.Queue()
        self._started = False

    def _create_board(self) -> ChessnutBoard:
        if settings.board_mode.lower() == "ble":
            return BleakChessnutBoard(address=settings.chessnut_address)
        return MockChessnutBoard()

    @property
    def mock_board(self) -> MockChessnutBoard | None:
        if isinstance(self.board, MockChessnutBoard):
            return self.board
        return None

    async def startup(self) -> None:
        if self._started:
            return
        await self.board.connect()
        await self.engine.start()
        profile = self.journal.get_profile()
        self.engine.configure(EngineSettings(elo=profile.engine_elo))
        self._started = True

    async def shutdown(self) -> None:
        await self.engine.stop()
        await self.board.disconnect()
        self._started = False

    async def start_game(self, user_color: str = "white") -> None:
        side = Side.WHITE if user_color == "white" else Side.BLACK
        self.game = GameLoop(self.board, self.engine, user_color=side)
        self.game.on_event(self._on_game_event)
        await self.game.start()

    async def reset_game(self) -> None:
        if self.game:
            await self.game.reset()

    async def _on_game_event(self, event: GameEvent) -> None:
        await self.events.put(event)
        if event.kind == "game_over" and self.game:
            await self._handle_game_over(event.detail)

    async def _handle_game_over(self, detail: dict[str, Any]) -> None:
        assert self.game is not None
        pgn = detail.get("pgn", "")
        result = detail.get("result", "*")
        profile = self.journal.get_profile()
        analysis: dict[str, Any] = {"result": result}
        try:
            board = self.game.state.board
            analysis["final_eval"] = await self.engine.analyse(board)
        except Exception as exc:
            logger.warning("Análise final falhou: %s", exc)

        user_color = self.game.state.user_color.value
        review = await self.coach.post_game_review(
            pgn, analysis, profile.__dict__
        )
        themes = await self.coach.extract_analysis_themes(review)
        analysis["recurring_themes"] = themes
        game_id = self.journal.record_game(
            result=result,
            pgn=pgn,
            user_color=user_color,
            engine_elo=profile.engine_elo,
            analysis=analysis,
        )
        self.journal.add_coach_note("post_game", review)

        new_profile = self.journal.get_profile()
        self.engine.configure(EngineSettings(elo=new_profile.engine_elo))

        await self.events.put(
            GameEvent(
                kind="coach_review",
                detail={"game_id": game_id, "review": review, "profile": new_profile.__dict__},
            )
        )

    async def simulate_move(self, uci: str) -> None:
        mock = self.mock_board
        if not mock:
            raise RuntimeError("Simulação só disponível em board_mode=mock")
        await mock.apply_uci_move(uci)

    def status(self) -> dict[str, Any]:
        profile = self.journal.get_profile()
        game_info: dict[str, Any] | None = None
        if self.game:
            st = self.game.state
            game_info = {
                "fen": st.board.fen(),
                "phase": st.phase.value,
                "moves": st.move_history_san,
                "result": st.result,
                "user_color": st.user_color.value,
            }
        return {
            "board_mode": settings.board_mode,
            "board_connected": self.board.connected,
            "profile": profile.__dict__,
            "game": game_info,
        }

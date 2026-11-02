"""Loop de jogo: detecta movimentos do tabuleiro, valida e responde com o motor."""

from __future__ import annotations

import asyncio
import logging
from dataclasses import dataclass, field
from enum import Enum
from typing import Any

import chess

from chesstier.board.base import ChessnutBoard
from chesstier.board.mock_board import MockChessnutBoard
from chesstier.engine.stockfish_engine import StockfishEngine

logger = logging.getLogger(__name__)


class GamePhase(str, Enum):
    WAITING_USER = "waiting_user"
    WAITING_ENGINE = "waiting_engine"
    GAME_OVER = "game_over"


class Side(str, Enum):
    WHITE = "white"
    BLACK = "black"


@dataclass
class GameEvent:
    kind: str
    detail: dict[str, Any] = field(default_factory=dict)


@dataclass
class GameState:
    board: chess.Board = field(default_factory=chess.Board)
    phase: GamePhase = GamePhase.WAITING_USER
    user_color: Side = Side.WHITE
    last_placement: str = ""
    pending_engine_move: chess.Move | None = None
    result: str | None = None
    move_history_san: list[str] = field(default_factory=list)


def infer_move_from_placements(
    prev: chess.Board, new_placement: str
) -> chess.Move | None:
    """
    Infere a jogada legal que leva de prev.board_fen() a new_placement.
    Retorna None se não houver exatamente uma jogada legal compatível.
    """
    if prev.board_fen() == new_placement:
        return None

    candidates: list[chess.Move] = []
    for move in prev.legal_moves:
        board_copy = prev.copy()
        board_copy.push(move)
        if board_copy.board_fen() == new_placement:
            candidates.append(move)

    if len(candidates) == 1:
        return candidates[0]
    if len(candidates) > 1:
        logger.warning("Ambiguidade na detecção de jogada: %d candidatos", len(candidates))
    return None


class GameLoop:
    def __init__(
        self,
        board: ChessnutBoard,
        engine: StockfishEngine,
        user_color: Side = Side.WHITE,
    ) -> None:
        self.board_iface = board
        self.engine = engine
        self.state = GameState(user_color=user_color)
        self._event_handlers: list[Any] = []
        self._lock = asyncio.Lock()
        self._engine_task: asyncio.Task[None] | None = None

    def on_event(self, handler: Any) -> None:
        self._event_handlers.append(handler)

    async def start(self) -> None:
        self.state.board.reset()
        self.state.phase = GamePhase.WAITING_USER
        self.state.last_placement = self.state.board.board_fen()
        self.board_iface.on_placement(self._on_placement)
        await self.board_iface.start_position_stream()

        if self.state.user_color == Side.BLACK:
            self.state.phase = GamePhase.WAITING_ENGINE
            await self._engine_reply()

    async def _emit(self, kind: str, **detail: Any) -> None:
        event = GameEvent(kind=kind, detail=detail)
        for h in self._event_handlers:
            result = h(event)
            if asyncio.iscoroutine(result):
                await result

    async def _on_placement(self, placement: str) -> None:
        async with self._lock:
            await self._handle_placement(placement)

    async def _handle_placement(self, placement: str) -> None:
        if self.state.phase == GamePhase.GAME_OVER:
            return

        prev = self.state.board.copy()
        if placement == self.state.last_placement:
            return

        move = infer_move_from_placements(prev, placement)
        if move is None:
            await self._emit("placement_unrecognized", placement=placement)
            return

        is_user_turn = (
            self.state.user_color == Side.WHITE and prev.turn == chess.WHITE
        ) or (self.state.user_color == Side.BLACK and prev.turn == chess.BLACK)

        if not is_user_turn:
            if self.state.phase == GamePhase.WAITING_ENGINE:
                await self._emit(
                    "wrong_turn",
                    message="Aguarde a jogada do motor ou reposicione as peças.",
                )
            return

        prev.push(move)
        self.state.board = prev
        self.state.last_placement = placement
        self.state.move_history_san.append(prev.san(move))

        await self._emit(
            "user_move",
            uci=move.uci(),
            san=self.state.move_history_san[-1],
            fen=self.state.board.fen(),
        )

        if self.state.board.is_game_over():
            await self._finish_game()
            return

        self.state.phase = GamePhase.WAITING_ENGINE
        await self._engine_reply()

    async def _engine_reply(self) -> None:
        if self._engine_task and not self._engine_task.done():
            return
        self._engine_task = asyncio.create_task(self._run_engine_move())

    async def _run_engine_move(self) -> None:
        async with self._lock:
            board = self.state.board.copy()
            if board.is_game_over():
                return

            move = await self.engine.best_move(board)
            self.state.pending_engine_move = move
            board.push(move)
            self.state.board = board
            self.state.last_placement = board.board_fen()
            self.state.move_history_san.append(board.san(move))

            from_sq = chess.square_name(move.from_square)
            to_sq = chess.square_name(move.to_square)
            if isinstance(self.board_iface, MockChessnutBoard):
                await self.board_iface.set_placement_quiet(board.board_fen())
            await self.board_iface.set_leds({from_sq, to_sq})

            await self._emit(
                "engine_move",
                uci=move.uci(),
                san=self.state.move_history_san[-1],
                from_sq=from_sq,
                to_sq=to_sq,
                fen=board.fen(),
            )

            if board.is_game_over():
                await self._finish_game()
            else:
                self.state.phase = GamePhase.WAITING_USER

    async def _finish_game(self) -> None:
        self.state.phase = GamePhase.GAME_OVER
        result = self.state.board.result(claim_draw=True)
        self.state.result = result
        await self.board_iface.clear_leds()
        await self._emit("game_over", result=result, pgn=self.export_pgn())

    def export_pgn(self) -> str:
        game = chess.pgn.Game()
        game.headers["Event"] = "ChessTier"
        node = game
        replay = chess.Board()
        for san in self.state.move_history_san:
            move = replay.parse_san(san)
            node = node.add_variation(move)
            replay.push(move)
        return str(game)

    async def reset(self) -> None:
        async with self._lock:
            self.state = GameState(user_color=self.state.user_color)
            self.state.last_placement = self.state.board.board_fen()
            await self.board_iface.clear_leds()
            await self._emit("reset", fen=self.state.board.fen())
            if self.state.user_color == Side.BLACK:
                self.state.phase = GamePhase.WAITING_ENGINE
                await self._engine_reply()

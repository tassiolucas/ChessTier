"""Simulador de tabuleiro Chessnut para desenvolvimento sem hardware."""

from __future__ import annotations

import asyncio
import chess

from chesstier.board.base import BatteryInfo, ChessnutBoard, PlacementCallback
from chesstier.board.protocol import encode_fen_notification_from_placement, encode_led_command


class MockChessnutBoard(ChessnutBoard):
    def __init__(self) -> None:
        self._connected = False
        self._callback: PlacementCallback | None = None
        self._placement = chess.STARTING_FEN.split(" ")[0]
        self._led_squares: set[str] = set()
        self._lock = asyncio.Lock()

    @property
    def connected(self) -> bool:
        return self._connected

    @property
    def placement(self) -> str:
        return self._placement

    @property
    def led_squares(self) -> set[str]:
        return set(self._led_squares)

    async def connect(self) -> None:
        self._connected = True

    async def disconnect(self) -> None:
        self._connected = False

    async def start_position_stream(self) -> None:
        if self._callback:
            await self._notify()

    def on_placement(self, callback: PlacementCallback) -> None:
        self._callback = callback

    async def set_leds(self, squares: set[str]) -> None:
        self._led_squares = set(squares)

    async def clear_leds(self) -> None:
        self._led_squares = set()

    async def read_battery(self) -> BatteryInfo | None:
        return BatteryInfo(percent=100, charging=False)

    async def apply_uci_move(self, uci: str) -> None:
        """Simula o usuário movendo peças no tabuleiro físico."""
        async with self._lock:
            board = chess.Board(f"{self._placement} w - - 0 1")
            move = chess.Move.from_uci(uci)
            if move not in board.legal_moves:
                raise ValueError(f"Jogada ilegal no simulador: {uci}")
            board.push(move)
            self._placement = board.board_fen()
            await self._notify()

    async def set_placement(self, placement: str) -> None:
        """Define posição arbitrária (útil em testes)."""
        async with self._lock:
            self._placement = placement
            await self._notify()

    async def set_placement_quiet(self, placement: str) -> None:
        """Atualiza posição (ex.: após lance do motor) sem inferir jogada do usuário."""
        async with self._lock:
            self._placement = placement
            await self._notify()

    async def _notify(self) -> None:
        if not self._callback:
            return
        cb = self._callback
        placement = self._placement
        result = cb(placement)
        if asyncio.iscoroutine(result):
            await result

    def build_fen_packet(self) -> bytes:
        return encode_fen_notification_from_placement(self._placement)

    def last_led_command(self) -> bytes:
        return encode_led_command(self._led_squares)

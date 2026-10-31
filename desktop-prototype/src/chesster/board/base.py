"""Interface abstrata do tabuleiro."""

from __future__ import annotations

import asyncio
from abc import ABC, abstractmethod
from collections.abc import Awaitable, Callable
from dataclasses import dataclass
from typing import Protocol

PlacementCallback = Callable[[str], Awaitable[None] | None]


@dataclass
class BatteryInfo:
    percent: int
    charging: bool


class ChessnutBoard(ABC):
    @abstractmethod
    async def connect(self) -> None: ...

    @abstractmethod
    async def disconnect(self) -> None: ...

    @abstractmethod
    async def start_position_stream(self) -> None: ...

    @abstractmethod
    def on_placement(self, callback: PlacementCallback) -> None: ...

    @abstractmethod
    async def set_leds(self, squares: set[str]) -> None: ...

    @abstractmethod
    async def clear_leds(self) -> None: ...

    @abstractmethod
    async def read_battery(self) -> BatteryInfo | None: ...

    @property
    @abstractmethod
    def connected(self) -> bool: ...


class BoardFactory(Protocol):
    async def create(self) -> ChessnutBoard: ...

"""Conexão BLE real com tabuleiros Chessnut via bleak."""

from __future__ import annotations

import asyncio
import logging
from typing import Any

from bleak import BleakClient, BleakScanner
from bleak.backends.device import BLEDevice

from chesstier.board.base import BatteryInfo, ChessnutBoard, PlacementCallback
from chesstier.board.protocol import (
    BLE_MTU_TARGET,
    CMD_BATTERY,
    CMD_ENABLE_FEN,
    CMD_NOTIFY_UUID,
    CMD_WRITE_UUID,
    FEN_CHAR_UUID,
    decode_fen_notification,
    encode_led_command,
)

logger = logging.getLogger(__name__)

CHESSNUT_NAME_PREFIX = "Chessnut"


class BleakChessnutBoard(ChessnutBoard):
    def __init__(self, address: str | None = None) -> None:
        self._address = address
        self._client: BleakClient | None = None
        self._callback: PlacementCallback | None = None
        self._connected = False
        self._battery_future: asyncio.Future[BatteryInfo] | None = None

    @property
    def connected(self) -> bool:
        return self._connected and self._client is not None and self._client.is_connected

    async def connect(self) -> None:
        device = await self._resolve_device()
        self._client = BleakClient(device, disconnected_callback=self._on_disconnect)
        await self._client.connect()
        try:
            await self._client.request_mtu(BLE_MTU_TARGET)
        except Exception as exc:
            logger.warning("Não foi possível definir MTU %s: %s", BLE_MTU_TARGET, exc)

        await self._client.start_notify(FEN_CHAR_UUID, self._on_fen)
        await self._client.start_notify(CMD_NOTIFY_UUID, self._on_cmd_response)
        self._connected = True
        logger.info("Conectado ao Chessnut: %s", device.address)

    async def disconnect(self) -> None:
        if self._client and self._client.is_connected:
            await self._client.disconnect()
        self._connected = False
        self._client = None

    async def start_position_stream(self) -> None:
        await self._write_cmd(CMD_ENABLE_FEN)

    def on_placement(self, callback: PlacementCallback) -> None:
        self._callback = callback

    async def set_leds(self, squares: set[str]) -> None:
        await self._write_cmd(encode_led_command(squares))

    async def clear_leds(self) -> None:
        await self.set_leds(set())

    async def read_battery(self) -> BatteryInfo | None:
        loop = asyncio.get_running_loop()
        self._battery_future = loop.create_future()
        await self._write_cmd(CMD_BATTERY)
        try:
            return await asyncio.wait_for(self._battery_future, timeout=5.0)
        except asyncio.TimeoutError:
            logger.warning("Timeout ao ler bateria")
            return None
        finally:
            self._battery_future = None

    async def _resolve_device(self) -> BLEDevice:
        if self._address:
            devices = await BleakScanner.discover(timeout=8.0)
            for d in devices:
                if d.address == self._address:
                    return d
            raise RuntimeError(f"Dispositivo não encontrado: {self._address}")

        devices = await BleakScanner.discover(timeout=10.0)
        candidates = [
            d
            for d in devices
            if d.name and d.name.startswith(CHESSNUT_NAME_PREFIX)
        ]
        if not candidates:
            raise RuntimeError(
                "Nenhum tabuleiro Chessnut encontrado. Feche o app oficial e tente de novo."
            )
        if len(candidates) > 1:
            logger.warning("Vários Chessnut encontrados; usando o primeiro: %s", candidates[0].name)
        return candidates[0]

    async def _write_cmd(self, data: bytes) -> None:
        if not self._client or not self._client.is_connected:
            raise RuntimeError("Tabuleiro não conectado")
        await self._client.write_gatt_char(CMD_WRITE_UUID, data, response=False)

    def _on_disconnect(self, _client: BleakClient) -> None:
        self._connected = False
        logger.info("Tabuleiro desconectado")

    def _on_fen(self, _handle: int, data: bytearray) -> None:
        try:
            placement = decode_fen_notification(bytes(data))
        except ValueError as exc:
            logger.debug("Pacote FEN ignorado: %s", exc)
            return
        if self._callback:
            result = self._callback(placement)
            if asyncio.iscoroutine(result):
                asyncio.create_task(result)

    def _on_cmd_response(self, _handle: int, data: bytearray) -> None:
        if len(data) >= 4 and data[0] == 0x2A and data[1] == 0x02 and self._battery_future:
            level = data[2]
            charging = bool(level & 0x80)
            percent = level & 0x7F
            if not self._battery_future.done():
                self._battery_future.set_result(BatteryInfo(percent=percent, charging=charging))


async def scan_chessnut_devices(timeout: float = 8.0) -> list[dict[str, Any]]:
    devices = await BleakScanner.discover(timeout=timeout)
    return [
        {"name": d.name, "address": d.address}
        for d in devices
        if d.name and d.name.startswith(CHESSNUT_NAME_PREFIX)
    ]

"""Testes do loop de jogo com tabuleiro simulado."""

import asyncio

import chess
import pytest

from chesstier.board.mock_board import MockChessnutBoard
from chesstier.engine.stockfish_engine import EngineSettings, StockfishEngine
from chesstier.game.loop import GameLoop, Side, infer_move_from_placements


@pytest.mark.asyncio
async def test_infer_move_single_candidate() -> None:
    prev = chess.Board()
    move = chess.Move.from_uci("e2e4")
    after = prev.copy()
    after.push(move)
    inferred = infer_move_from_placements(prev, after.board_fen())
    assert inferred == move


@pytest.mark.asyncio
async def test_game_loop_user_move_and_engine_reply() -> None:
    stockfish = StockfishEngine()
    try:
        await stockfish.start()
    except chess.engine.EngineError:
        pytest.skip("Stockfish não instalado")
    stockfish.configure(EngineSettings(elo=1200, depth=6, movetime_ms=200))

    board = MockChessnutBoard()
    await board.connect()

    events: list[str] = []

    async def collect(ev):
        events.append(ev.kind)

    loop = GameLoop(board, stockfish, user_color=Side.WHITE)
    loop.on_event(collect)
    await loop.start()

    await board.apply_uci_move("e2e4")

    for _ in range(40):
        if "engine_move" in events:
            break
        await asyncio.sleep(0.05)

    assert "user_move" in events
    assert "engine_move" in events
    assert loop.state.board.fullmove_number >= 1

    await stockfish.stop()
    await board.disconnect()

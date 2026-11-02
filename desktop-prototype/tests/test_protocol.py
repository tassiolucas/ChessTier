"""Testes de decodificação do protocolo Chessnut."""

import chess

from chesstier.board.protocol import (
    decode_fen_notification,
    encode_fen_notification_from_placement,
    encode_led_command,
    highlight_move,
    square_name_to_led_bit,
)


def test_roundtrip_starting_position() -> None:
    placement = chess.STARTING_FEN.split(" ")[0]
    packet = encode_fen_notification_from_placement(placement)
    assert len(packet) == 36
    decoded = decode_fen_notification(packet)
    assert decoded == placement


def test_decode_matches_python_chess_board_fen() -> None:
    board = chess.Board()
    board.push_san("e4")
    board.push_san("e5")
    board.push_san("Nf3")
    placement = board.board_fen()
    packet = encode_fen_notification_from_placement(placement)
    assert decode_fen_notification(packet) == placement


def test_led_highlight_move() -> None:
    cmd = highlight_move("e2", "e4")
    assert cmd[:2] == bytes([0x0A, 0x08])
    assert len(cmd) == 10
    bi, bit = square_name_to_led_bit("e4")
    assert cmd[2 + bi] & (1 << bit)


def test_empty_led_command() -> None:
    assert encode_led_command(set()) == bytes([0x0A, 0x08, 0, 0, 0, 0, 0, 0, 0, 0])

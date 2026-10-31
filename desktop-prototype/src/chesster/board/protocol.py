"""Protocolo BLE Chessnut: decodificação de posição e comandos LED."""

from __future__ import annotations

# Mapeamento oficial (Chessnut_eBoards README)
PIECE_BY_NIBBLE: tuple[str, ...] = (
    "",
    "q",
    "k",
    "b",
    "p",
    "n",
    "R",
    "P",
    "r",
    "B",
    "N",
    "Q",
    "K",
)

FEN_SERVICE_UUID = "1b7e8261-2877-41c3-b46e-cf057c562023"
FEN_CHAR_UUID = "1b7e8262-2877-41c3-b46e-cf057c562023"
CMD_SERVICE_UUID = "1b7e8271-2877-41c3-b46e-cf057c562023"
CMD_WRITE_UUID = "1b7e8272-2877-41c3-b46e-cf057c562023"
CMD_NOTIFY_UUID = "1b7e8273-2877-41c3-b46e-cf057c562023"

CMD_ENABLE_FEN = bytes([0x21, 0x01, 0x00])
CMD_BATTERY = bytes([0x29, 0x01, 0x00])
BLE_MTU_TARGET = 500

LED_CMD_HEADER = bytes([0x0A, 0x08])


def nibble_to_piece(nibble: int) -> str:
    nibble &= 0x0F
    if nibble >= len(PIECE_BY_NIBBLE):
        return ""
    return PIECE_BY_NIBBLE[nibble]


def square_index_to_name(index: int) -> str:
    """Índice 0=h8 .. 63=a1 (ordem Chessnut)."""
    row = index // 8
    col = 7 - (index % 8)
    file_char = chr(ord("a") + col)
    rank = 8 - row
    return f"{file_char}{rank}"


def square_name_to_led_bit(square: str) -> tuple[int, int]:
    """Retorna (byte_index 0-7, bit 0-7) para LEDs Chessnut."""
    file_idx = ord(square[0]) - ord("a")
    rank = int(square[1])
    byte_index = 8 - rank
    bit = 7 - file_idx
    return byte_index, bit


def decode_position_bytes(data: bytes) -> str:
    """
    Converte bytes [2:34] de notificação de 36 bytes em placement FEN (só peças).
    Ordem: h8, g8, ... a8, h7, ... a1.
    """
    if len(data) < 34:
        raise ValueError(f"Pacote FEN curto: {len(data)} bytes (esperado >= 34)")

    fen_rows: list[str] = []
    for row in range(8):
        row_fen = ""
        empty = 0
        for col in range(7, -1, -1):
            index = (row * 8 + col) // 2 + 2
            byte_val = data[index]
            piece_val = (byte_val & 0x0F) if col % 2 == 0 else (byte_val >> 4)
            piece = nibble_to_piece(piece_val)
            if not piece:
                empty += 1
            else:
                if empty:
                    row_fen += str(empty)
                    empty = 0
                row_fen += piece
        if empty:
            row_fen += str(empty)
        fen_rows.append(row_fen)
    return "/".join(fen_rows)


def decode_fen_notification(packet: bytes) -> str:
    """Decodifica pacote completo de 36 bytes."""
    if len(packet) != 36:
        raise ValueError(f"Notificação FEN deve ter 36 bytes, recebeu {len(packet)}")
    return decode_position_bytes(packet)


def placement_to_board_matrix(placement: str) -> list[list[str]]:
    rows = placement.split("/")
    if len(rows) != 8:
        raise ValueError("Placement FEN inválido")
    board: list[list[str]] = []
    for row_fen in rows:
        row: list[str] = []
        for ch in row_fen:
            if ch.isdigit():
                row.extend([""] * int(ch))
            else:
                row.append(ch)
        if len(row) != 8:
            raise ValueError(f"Linha FEN com {len(row)} casas")
        board.append(row)
    return board


def encode_led_command(lit_squares: set[str]) -> bytes:
    """Monta comando de 10 bytes (header + 8 bytes LED)."""
    led_bytes = bytearray(8)
    for sq in lit_squares:
        if len(sq) != 2:
            continue
        bi, bit = square_name_to_led_bit(sq)
        led_bytes[bi] |= 1 << bit
    return LED_CMD_HEADER + bytes(led_bytes)


def highlight_move(from_sq: str, to_sq: str) -> bytes:
    return encode_led_command({from_sq, to_sq})


def encode_fen_notification_from_placement(placement: str) -> bytes:
    """Simulador: monta pacote de 36 bytes a partir de placement FEN."""
    board = placement_to_board_matrix(placement)
    packet = bytearray(36)
    packet[0:2] = bytes([0x00, 0x00])

    square_order: list[tuple[int, int]] = []
    for row in range(8):
        for col in range(7, -1, -1):
            square_order.append((row, col))

    for i in range(0, 64, 2):
        sq0 = square_order[i]
        sq1 = square_order[i + 1]

        def piece_nibble(r: int, c: int) -> int:
            ch = board[r][c]
            if not ch:
                return 0
            try:
                return PIECE_BY_NIBBLE.index(ch)
            except ValueError as e:
                raise ValueError(f"Peça desconhecida: {ch!r}") from e

        low = piece_nibble(sq0[0], sq0[1])
        high = piece_nibble(sq1[0], sq1[1])
        packet[2 + i // 2] = (high << 4) | low

    return bytes(packet)

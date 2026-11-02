package app.chesstier.board

/** Protocolo oficial Chessnut (Chessnut_eBoards). */

object ChessnutUuids {
    const val FEN_SERVICE = "1b7e8261-2877-41c3-b46e-cf057c562023"
    const val FEN_CHAR = "1b7e8262-2877-41c3-b46e-cf057c562023"
    const val CMD_SERVICE = "1b7e8271-2877-41c3-b46e-cf057c562023"
    const val CMD_WRITE = "1b7e8272-2877-41c3-b46e-cf057c562023"
    const val CMD_NOTIFY = "1b7e8273-2877-41c3-b46e-cf057c562023"
}

val CMD_ENABLE_FEN = byteArrayOf(0x21, 0x01, 0x00)
val CMD_READ_BATTERY = byteArrayOf(0x29, 0x01, 0x00)

private val PIECE_BY_NIBBLE = arrayOf(
    "", "q", "k", "b", "p", "n", "R", "P", "r", "B", "N", "Q", "K",
)

fun decodeFenNotification(packet: ByteArray): String {
    require(packet.size == 36) { "Notificação FEN deve ter 36 bytes, recebeu ${packet.size}" }
    return decodePositionBytes(packet)
}

fun decodePositionBytes(data: ByteArray): String {
    require(data.size >= 34) { "Pacote curto: ${data.size}" }
    val rows = buildList {
        for (row in 0 until 8) {
            var rowFen = StringBuilder()
            var empty = 0
            for (col in 7 downTo 0) {
                val index = (row * 8 + col) / 2 + 2
                val byteVal = data[index].toInt() and 0xFF
                val pieceVal = if (col % 2 == 0) byteVal and 0x0F else byteVal shr 4
                val piece = nibbleToPiece(pieceVal)
                if (piece.isEmpty()) {
                    empty++
                } else {
                    if (empty > 0) {
                        rowFen.append(empty)
                        empty = 0
                    }
                    rowFen.append(piece)
                }
            }
            if (empty > 0) rowFen.append(empty)
            add(rowFen.toString())
        }
    }
    return rows.joinToString("/")
}

fun nibbleToPiece(nibble: Int): String {
    val v = nibble and 0x0F
    return if (v in PIECE_BY_NIBBLE.indices) PIECE_BY_NIBBLE[v] else ""
}

fun squareNameToLedBit(square: String): Pair<Int, Int> {
    val fileIdx = square[0].code - 'a'.code
    val rank = square[1].digitToInt()
    val byteIndex = 8 - rank
    val bit = 7 - fileIdx
    return byteIndex to bit
}

fun encodeLedCommand(litSquares: Set<String>): ByteArray {
    val led = ByteArray(8)
    for (sq in litSquares) {
        if (sq.length != 2) continue
        val (bi, bit) = squareNameToLedBit(sq)
        led[bi] = (led[bi].toInt() or (1 shl bit)).toByte()
    }
    return byteArrayOf(0x0A, 0x08) + led
}

fun highlightMove(fromSq: String, toSq: String): ByteArray =
    encodeLedCommand(setOf(fromSq, toSq))

/** Junta notifies BLE até fechar um pacote de posição (0x01 0x24 + 34 bytes). */
class FenPacketAssembler {
    private var buffer = ByteArray(0)

    fun push(chunk: ByteArray): List<ByteArray> {
        if (chunk.isEmpty()) return emptyList()
        buffer += chunk
        val packets = mutableListOf<ByteArray>()
        var index = 0
        while (index < buffer.size) {
            if (buffer[index] != HEADER_0) {
                index++
                continue
            }
            if (index + 1 >= buffer.size) break
            if (buffer[index + 1] != HEADER_1) {
                index++
                continue
            }
            if (index + PACKET_SIZE > buffer.size) break
            packets += buffer.copyOfRange(index, index + PACKET_SIZE)
            index += PACKET_SIZE
        }
        buffer = if (index < buffer.size) buffer.copyOfRange(index, buffer.size) else ByteArray(0)
        if (buffer.size > 4096) buffer = buffer.copyOfRange(buffer.size - PACKET_SIZE, buffer.size)
        return packets
    }

    private companion object {
        val HEADER_0 = 0x01.toByte()
        val HEADER_1 = 0x24.toByte()
        const val PACKET_SIZE = 36
    }
}

fun encodeFenNotificationFromPlacement(placement: String): ByteArray {
    val board = placementToMatrix(placement)
    val packet = ByteArray(36)
    val order = buildList {
        for (row in 0 until 8) {
            for (col in 7 downTo 0) {
                add(row to col)
            }
        }
    }
    for (i in 0 until 64 step 2) {
        val (r0, c0) = order[i]
        val (r1, c1) = order[i + 1]
        fun nibble(r: Int, c: Int): Int {
            val ch = board[r][c]
            if (ch.isEmpty()) return 0
            val idx = PIECE_BY_NIBBLE.indexOf(ch)
            require(idx >= 0) { "Peça desconhecida: $ch" }
            return idx
        }
        val low = nibble(r0, c0)
        val high = nibble(r1, c1)
        packet[2 + i / 2] = ((high shl 4) or low).toByte()
    }
    return packet
}

private fun placementToMatrix(placement: String): List<List<String>> =
    placement.split("/").map { rowFen ->
        buildList {
            for (ch in rowFen) {
                if (ch.isDigit()) {
                    repeat(ch.digitToInt()) { add("") }
                } else {
                    add(ch.toString())
                }
            }
        }.also { require(it.size == 8) { "Linha inválida" } }
    }.also { require(it.size == 8) }

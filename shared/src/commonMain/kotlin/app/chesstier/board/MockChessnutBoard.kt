package app.chesstier.board

import app.chesstier.chess.ChessGame
import app.chesstier.chess.fenPlacementToMatrix
import app.chesstier.chess.matrixToPlacement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Tabuleiro simulado. Como o tabuleiro físico, ele só move peças: não conhece
 * a vez de jogar nem valida regras (isso é papel do GameLoop).
 */
class MockChessnutBoard : ChessnutBoard {
    private val mutex = Mutex()
    private var listener: (suspend (String) -> Unit)? = null

    override val connectsOnInitialize = true
    override val connected = MutableStateFlow(false)
    override val lastPlacement = MutableStateFlow<String?>(ChessGame.STARTING_PLACEMENT)
    override val link = MutableStateFlow(BoardLink(message = "Simulador"))
    override val battery = MutableStateFlow<BatteryInfo?>(BatteryInfo(100, false))

    var ledSquares: Set<String> = emptySet()
        private set

    override suspend fun connect() {
        connected.value = true
        link.value = BoardLink(BoardPhase.Connected, "Simulador", "Simulador")
    }

    override suspend fun disconnect() {
        connected.value = false
        link.value = BoardLink(message = "Simulador desconectado")
    }

    override suspend fun startPositionStream() {
        notifyPlacement()
    }

    override fun setPlacementListener(listener: suspend (String) -> Unit) {
        this.listener = listener
    }

    override suspend fun setLeds(squares: Set<String>) {
        ledSquares = squares
    }

    override suspend fun clearLeds() {
        ledSquares = emptySet()
    }

    override suspend fun readBattery(): BatteryInfo = BatteryInfo(100, false)

    override fun markUnavailable(message: String) {
        link.value = BoardLink(BoardPhase.Error, message)
    }

    /**
     * Move as peças como uma pessoa faria no tabuleiro (inclui torre no roque,
     * peão capturado en passant e promoção) e notifica a nova posição.
     */
    suspend fun applyUciMove(uci: String) {
        require(uci.length in 4..5) { "Lance UCI inválido: $uci" }
        val next = mutex.withLock {
            val matrix = fenPlacementToMatrix(lastPlacement.value ?: ChessGame.STARTING_PLACEMENT)
                .map { it.toMutableList() }
            val from = uci.substring(0, 2)
            val to = uci.substring(2, 4)
            val (fr, ff) = cell(from)
            val (tr, tf) = cell(to)
            val piece = matrix[fr][ff]
            require(piece.isNotEmpty()) { "Não há peça em $from" }
            val target = matrix[tr][tf]
            matrix[tr][tf] = piece
            matrix[fr][ff] = ""
            if (piece.equals("k", ignoreCase = true) && kotlin.math.abs(ff - tf) == 2) {
                val rookFrom = if (tf > ff) 7 else 0
                val rookTo = if (tf > ff) 5 else 3
                matrix[fr][rookTo] = matrix[fr][rookFrom]
                matrix[fr][rookFrom] = ""
            }
            if (piece.equals("p", ignoreCase = true) && ff != tf && target.isEmpty()) {
                matrix[fr][tf] = ""
            }
            if (uci.length == 5) {
                val promo = uci[4]
                matrix[tr][tf] = if (piece[0].isUpperCase()) promo.uppercase() else promo.lowercase()
            }
            matrixToPlacement(matrix).also { lastPlacement.value = it }
        }
        listener?.invoke(next)
    }

    /** Coloca uma posição arbitrária e notifica (útil para simular estados intermediários). */
    suspend fun setPlacement(placement: String) {
        mutex.withLock { lastPlacement.value = placement }
        listener?.invoke(placement)
    }

    /** Coloca uma posição sem notificar (o motor "move" a peça no simulador). */
    suspend fun setPlacementQuiet(placement: String) = mutex.withLock {
        lastPlacement.value = placement
    }

    private suspend fun notifyPlacement() {
        val p = lastPlacement.value ?: return
        listener?.invoke(p)
    }

    private fun cell(square: String): Pair<Int, Int> = (8 - square[1].digitToInt()) to (square[0] - 'a')
}

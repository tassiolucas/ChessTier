package app.chesster.board

import app.chesster.chess.ChessGame
import app.chesster.chess.Move
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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

    suspend fun applyUciMove(uci: String) {
        val game = ChessGame(lastPlacement.value ?: ChessGame.STARTING_PLACEMENT)
        val move = uciToMove(uci)
        check(game.applyMove(move)) { "Lance ilegal: $uci" }
        mutex.withLock {
            lastPlacement.value = game.placement
        }
        notifyPlacement()
    }

    suspend fun reportPlacement(placement: String) {
        mutex.withLock {
            lastPlacement.value = placement
        }
        notifyPlacement()
    }

    suspend fun setPlacementQuiet(placement: String) = mutex.withLock {
        suppressNotifications = true
        lastPlacement.value = placement
        suppressNotifications = false
    }

    var suppressNotifications: Boolean = false

    private suspend fun notifyPlacement() {
        if (suppressNotifications) return
        val p = lastPlacement.value ?: return
        listener?.invoke(p)
    }

    private fun uciToMove(uci: String): Move {
        val promo = if (uci.length == 5) uci[4] else null
        return Move(uci.substring(0, 2), uci.substring(2, 4), promo)
    }
}

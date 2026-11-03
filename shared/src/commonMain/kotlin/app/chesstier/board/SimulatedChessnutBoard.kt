package app.chesstier.board

import app.chesstier.chess.ChessGame
import app.chesstier.chess.fenPlacementToMatrix
import app.chesstier.chess.matrixToPlacement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Chessnut Go simulado. A facade o trata como tabuleiro físico (não é um [MockChessnutBoard]):
 * quem usa decide cada posição que ele envia, liga e derruba a conexão e lê os LEDs acesos.
 * Serve para os testes, para o simulador de partidas e para o emulador, que não tem Bluetooth.
 */
class SimulatedChessnutBoard(
    placement: String? = ChessGame.STARTING_PLACEMENT,
    connected: Boolean = true,
    private val deviceName: String = "Chessnut Go (simulado)",
) : ChessnutBoard {
    override val connectsOnInitialize = false

    private val _connected = MutableStateFlow(connected)
    override val connected: StateFlow<Boolean> = _connected

    private val _lastPlacement = MutableStateFlow(placement)
    override val lastPlacement: StateFlow<String?> = _lastPlacement

    private val _link = MutableStateFlow(linkFor(connected))
    override val link: StateFlow<BoardLink> = _link

    override val battery: StateFlow<BatteryInfo?> = MutableStateFlow(BatteryInfo(percent = 80, charging = false))

    private val _leds = MutableStateFlow<Set<String>>(emptySet())
    /** Casas acesas agora, no referencial do tabuleiro (protocolo). */
    val ledState: StateFlow<Set<String>> = _leds
    val leds: Set<String> get() = _leds.value

    private var listener: (suspend (String) -> Unit)? = null

    override suspend fun connect() = plugIn()
    override suspend fun disconnect() = unplug()
    override suspend fun startPositionStream() {}
    override suspend fun setLeds(squares: Set<String>) { _leds.value = squares }
    override suspend fun clearLeds() { _leds.value = emptySet() }
    override suspend fun readBattery(): BatteryInfo? = battery.value
    override fun setPlacementListener(listener: suspend (String) -> Unit) { this.listener = listener }
    override fun markUnavailable(message: String) { _link.value = BoardLink(BoardPhase.Error, message) }

    /** Liga o tabuleiro (Bluetooth conectou). */
    fun plugIn() {
        _connected.value = true
        _link.value = linkFor(true)
    }

    /** Derruba a conexão (bateria, distância). As peças continuam onde estão. */
    fun unplug() {
        _connected.value = false
        _link.value = linkFor(false)
    }

    /** O tabuleiro manda esta posição (como uma notificação BLE). */
    suspend fun send(placement: String) {
        _lastPlacement.value = placement
        listener?.invoke(placement)
    }

    /** Mexe nas peças a partir da posição atual: "e2" to "" levanta, "e4" to "P" coloca. */
    suspend fun edit(vararg changes: Pair<String, String>) {
        val current = _lastPlacement.value ?: ChessGame.STARTING_PLACEMENT
        val m = fenPlacementToMatrix(current).map { it.toMutableList() }
        for ((square, piece) in changes) m[8 - square[1].digitToInt()][square[0] - 'a'] = piece
        send(matrixToPlacement(m))
    }

    private fun linkFor(connected: Boolean) =
        if (connected) BoardLink(BoardPhase.Connected, "Conectado", deviceName) else BoardLink()
}

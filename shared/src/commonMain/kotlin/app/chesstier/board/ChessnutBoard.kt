package app.chesstier.board

import kotlinx.coroutines.flow.StateFlow

data class BatteryInfo(val percent: Int, val charging: Boolean)

enum class BoardPhase { Idle, Searching, Connected, Error }

data class BoardLink(
    val phase: BoardPhase = BoardPhase.Idle,
    val message: String = "Desconectado",
    val deviceName: String? = null,
)

interface ChessnutBoard {
    val connectsOnInitialize: Boolean
    val connected: StateFlow<Boolean>
    val lastPlacement: StateFlow<String?>
    val link: StateFlow<BoardLink>
    val battery: StateFlow<BatteryInfo?>

    suspend fun connect()
    suspend fun disconnect()
    suspend fun startPositionStream()
    suspend fun setLeds(squares: Set<String>)
    suspend fun clearLeds()
    suspend fun readBattery(): BatteryInfo?
    fun setPlacementListener(listener: suspend (String) -> Unit)
    fun markUnavailable(message: String)
}

package app.chesster.board

import kotlinx.coroutines.flow.StateFlow

data class BatteryInfo(val percent: Int, val charging: Boolean)

interface ChessnutBoard {
    val connected: StateFlow<Boolean>
    val lastPlacement: StateFlow<String?>

    suspend fun connect()
    suspend fun disconnect()
    suspend fun startPositionStream()
    suspend fun setLeds(squares: Set<String>)
    suspend fun clearLeds()
    suspend fun readBattery(): BatteryInfo?
    fun setPlacementListener(listener: suspend (String) -> Unit)
}

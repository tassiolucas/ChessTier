package app.chesstier.board

import kotlinx.coroutines.flow.MutableStateFlow

/** Como o Chessnut antes de conectar: nenhuma leitura de posição ainda (placement = null). */
class AndroidLikeEmptyBoard : ChessnutBoard {
    override val connectsOnInitialize = false
    override val connected = MutableStateFlow(false)
    override val lastPlacement = MutableStateFlow<String?>(null)
    override val link = MutableStateFlow(BoardLink())
    override val battery = MutableStateFlow<BatteryInfo?>(null)
    override suspend fun connect() {}
    override suspend fun disconnect() {}
    override suspend fun startPositionStream() {}
    override suspend fun setLeds(squares: Set<String>) {}
    override suspend fun clearLeds() {}
    override suspend fun readBattery(): BatteryInfo? = null
    override fun setPlacementListener(listener: suspend (String) -> Unit) {}
    override fun markUnavailable(message: String) {}
}

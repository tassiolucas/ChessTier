package app.chesstier.game

import app.chesstier.platform.SystemTimeSource
import app.chesstier.platform.TimeSource

/** Controle de tempo da partida: tempo inicial por lado e acréscimo por lance (Fischer). Default 10+0. */
data class TimeControl(val initialMs: Long = 600_000L, val incrementMs: Long = 0L) {
    init {
        require(initialMs > 0) { "initialMs must be positive" }
        require(incrementMs >= 0) { "incrementMs must not be negative" }
    }

    companion object {
        val DEFAULT = TimeControl()
    }
}

/** Qual andar joga com relógio regressivo; os primeiros andares jogam sem pressão de tempo. */
object ClockPolicy {
    /** Primeiro andar com controle de tempo (andares anteriores usam relógio crescente). */
    const val FIRST_TIMED_FLOOR = 4

    /** Controle do andar [floor], ou null para relógio crescente sem derrota por tempo. Andar desconhecido: padrão. */
    fun timeControlFor(floor: Int?): TimeControl? =
        if (floor != null && floor < FIRST_TIMED_FLOOR) null else TimeControl.DEFAULT
}

fun PlayerColor.opposite(): PlayerColor =
    if (this == PlayerColor.WHITE) PlayerColor.BLACK else PlayerColor.WHITE

/**
 * Relógio de xadrez puro. Não tem thread própria: o tempo restante é calculado sob demanda
 * a partir do [TimeSource], então testes com relógio falso são determinísticos.
 * Com [timeControl] nulo o relógio é crescente: [remainingMs] devolve o tempo decorrido do lado e ninguém estoura.
 * Não é thread-safe; quem usa (o GameLoop) serializa o acesso.
 */
class GameClock(
    val timeControl: TimeControl? = TimeControl.DEFAULT,
    private val timeSource: TimeSource = SystemTimeSource,
    whiteMs: Long = timeControl?.initialMs ?: 0L,
    blackMs: Long = timeControl?.initialMs ?: 0L,
) {
    private var white = whiteMs.coerceAtLeast(0)
    private var black = blackMs.coerceAtLeast(0)
    private var running: PlayerColor? = null
    private var lastTick = 0L

    /** Lado cujo tempo está correndo agora; null se pausado ou parado. */
    val runningSide: PlayerColor? get() = running

    fun remainingMs(side: PlayerColor): Long {
        val stored = if (side == PlayerColor.WHITE) white else black
        val elapsed = if (running == side) timeSource.nowMs() - lastTick else 0L
        val spent = elapsed.coerceAtLeast(0)
        return if (timeControl == null) stored + spent else (stored - spent).coerceAtLeast(0)
    }

    /** Lado que estourou o tempo, ou null. */
    fun flagged(): PlayerColor? = if (timeControl == null) null else PlayerColor.entries.firstOrNull { remainingMs(it) == 0L }

    /** Faz correr o relógio de [side]; se outro lado corria, o tempo dele é fechado antes. */
    fun start(side: PlayerColor) {
        settle()
        running = side
        lastTick = timeSource.nowMs()
    }

    /** Fim do lance de quem corria: fecha o tempo dele, soma o acréscimo e passa a vez. No-op se parado. */
    fun switch() {
        val mover = running ?: return
        settle()
        val left = remainingMs(mover)
        if (timeControl == null) store(mover, left) else if (left > 0) store(mover, left + timeControl.incrementMs)
        running = mover.opposite()
        lastTick = timeSource.nowMs()
    }

    /** Congela o relógio (app em segundo plano, partida terminada, arrumação do tabuleiro). Idempotente. */
    fun pause() {
        settle()
        running = null
    }

    /** Volta a correr para [side]. Idempotente se já corre para ele. */
    fun resume(side: PlayerColor) {
        if (running == side) return
        start(side)
    }

    private fun settle() {
        val side = running ?: return
        store(side, remainingMs(side))
        lastTick = timeSource.nowMs()
    }

    private fun store(side: PlayerColor, value: Long) {
        if (side == PlayerColor.WHITE) white = value else black = value
    }
}

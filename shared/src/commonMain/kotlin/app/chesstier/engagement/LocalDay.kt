package app.chesstier.engagement

import app.chesstier.platform.deviceUtcOffsetMs

/** Deslocamento do fuso em ms no instante dado. Produção usa o do aparelho; testes injetam um fixo. */
fun interface UtcOffset {
    fun offsetMs(atMs: Long): Long
}

object DeviceUtcOffset : UtcOffset {
    override fun offsetMs(atMs: Long): Long = deviceUtcOffsetMs(atMs)
}

/** Dia local: dias desde 1970-01-01 contados na meia-noite do fuso, não na do UTC (AC-TRE-20). */
object LocalDay {
    private const val DAY_MS = 86_400_000L
    fun of(nowMs: Long, offset: UtcOffset): Long = (nowMs + offset.offsetMs(nowMs)).floorDiv(DAY_MS)
}

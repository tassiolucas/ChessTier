package app.chesstier.platform

/** Milissegundos desde 1970-01-01 UTC. */
expect fun currentTimeMillis(): Long

/** Fonte de tempo injetável: produção usa [SystemTimeSource]; testes usam um relógio falso. */
fun interface TimeSource {
    fun nowMs(): Long
}

object SystemTimeSource : TimeSource {
    override fun nowMs(): Long = currentTimeMillis()
}

/** Data no formato PGN (AAAA.MM.DD), em UTC. */
fun pgnDate(epochMillis: Long = currentTimeMillis()): String {
    val (y, m, d) = civilFromDays(floorDivLong(epochMillis, 86_400_000L))
    return "${y.toString().padStart(4, '0')}.${m.toString().padStart(2, '0')}.${d.toString().padStart(2, '0')}"
}

/** Data ISO-8601 (AAAA-MM-DDTHH:MM:SSZ), em UTC. */
fun isoTimestamp(epochMillis: Long = currentTimeMillis()): String {
    val days = floorDivLong(epochMillis, 86_400_000L)
    val secOfDay = (epochMillis - days * 86_400_000L) / 1000
    val (y, m, d) = civilFromDays(days)
    fun two(n: Long) = n.toString().padStart(2, '0')
    return "${y.toString().padStart(4, '0')}-${two(m.toLong())}-${two(d.toLong())}T" +
        "${two(secOfDay / 3600)}:${two(secOfDay % 3600 / 60)}:${two(secOfDay % 60)}Z"
}

private fun floorDivLong(a: Long, b: Long): Long {
    val q = a / b
    return if ((a % b != 0L) && ((a < 0) != (b < 0))) q - 1 else q
}

/** Algoritmo de Howard Hinnant: dias desde a época → (ano, mês, dia). */
private fun civilFromDays(daysSinceEpoch: Long): Triple<Long, Int, Int> {
    val z = daysSinceEpoch + 719_468
    val era = (if (z >= 0) z else z - 146_096) / 146_097
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
    val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
    return Triple(if (m <= 2) y + 1 else y, m, d)
}

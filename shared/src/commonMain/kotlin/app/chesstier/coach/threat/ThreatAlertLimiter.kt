package app.chesstier.coach.threat

/**
 * Frequency limit for the "critical moment" alert (#62): after an alert, stay quiet for [minGapPlies] plies,
 * so a threat that lingers is not announced on every move.
 */
class ThreatAlertLimiter(private val minGapPlies: Int = 6) {
    private var lastAlertPly: Int? = null

    /** true = an alert at [ply] would be allowed; does not start the quiet period. */
    fun canAlert(ply: Int): Boolean {
        val last = lastAlertPly
        return last == null || ply - last !in 0 until minGapPlies
    }

    /** true = alert at [ply] and start the quiet period. */
    fun tryAlert(ply: Int): Boolean {
        val last = lastAlertPly
        if (last != null && ply - last in 0 until minGapPlies) return false
        lastAlertPly = ply
        return true
    }

    fun reset() { lastAlertPly = null }
}

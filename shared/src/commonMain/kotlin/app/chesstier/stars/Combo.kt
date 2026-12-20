package app.chesstier.stars

import kotlin.math.pow

/** Right answers in a row inside a lesson, training or puzzle (AC-TRE-26). One hit is not a combo yet: it shows from x2. */
data class Combo(val streak: Int = 0, val best: Int = 0) {
    val visible: Boolean get() = streak >= 2
    val label: String? get() = if (visible) "x$streak" else null

    fun hit(): Combo = (streak + 1).let { Combo(it, maxOf(best, it)) }

    fun miss(): Combo = if (streak == 0) this else copy(streak = 0)
}

/** The combo sound: a major scale climbing from C5, one step per hit, capped at the octave. */
object ComboTone {
    const val TOP_STREAK = 8
    private val semitones = intArrayOf(0, 2, 4, 5, 7, 9, 11, 12)
    private const val BASE_HZ = 523.25
    private const val SAMPLE_RATE = 22_050
    private const val CLIP_MS = 140

    fun frequencyHz(streak: Int): Double =
        BASE_HZ * 2.0.pow(semitones[(streak.coerceIn(1, TOP_STREAK)) - 1] / 12.0)

    /** A short 16-bit mono WAV of the tone; both Android's MediaPlayer and iOS's AVAudioPlayer play it. */
    fun wav(streak: Int): ByteArray {
        val hz = frequencyHz(streak)
        val n = SAMPLE_RATE * CLIP_MS / 1000
        val data = ByteArray(n * 2)
        for (i in 0 until n) {
            val t = i.toDouble() / SAMPLE_RATE
            val fade = minOf(1.0, i / 200.0, (n - i) / 600.0) // short attack, soft release: no click
            val s = (kotlin.math.sin(2 * kotlin.math.PI * hz * t) * 0.35 * fade * Short.MAX_VALUE).toInt().toShort()
            data[2 * i] = (s.toInt() and 0xFF).toByte(); data[2 * i + 1] = (s.toInt() shr 8).toByte()
        }
        return header(data.size) + data
    }

    private fun header(dataSize: Int): ByteArray {
        fun le32(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
        fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
        return "RIFF".encodeToByteArray() + le32(36 + dataSize) + "WAVEfmt ".encodeToByteArray() + le32(16) + le16(1) + le16(1) +
            le32(SAMPLE_RATE) + le32(SAMPLE_RATE * 2) + le16(2) + le16(16) + "data".encodeToByteArray() + le32(dataSize)
    }
}

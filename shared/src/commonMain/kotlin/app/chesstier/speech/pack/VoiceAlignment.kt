package app.chesstier.speech.pack

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Uma palavra falada e quando (ms desde o início do áudio). */
data class AlignedWord(val text: String, val startMs: Long, val endMs: Long)

@Serializable
internal class AlignedWordDto(val w: String = "", val start: Double = 0.0, val end: Double = 0.0)

@Serializable
internal class AlignmentDto(val words: List<AlignedWordDto> = emptyList())

/**
 * Alinhamento palavra a palavra de uma fala (o JSON ao lado do MP3, gerado com os tempos do ElevenLabs).
 * Serve só para revelar o balão no ritmo da voz; sem ele o balão usa a digitação normal.
 */
class VoiceAlignment internal constructor(val words: List<AlignedWord>) {
    /** Quantas palavras já começaram a ser ditas em [positionMs]. */
    fun revealedWords(positionMs: Long): Int = words.count { it.startMs <= positionMs }

    /**
     * Quantos caracteres de [plain] (o texto do balão, sem marcas de termo) já aparecem em [positionMs].
     * Cada palavra entra inteira, quando começa a ser dita. Se o balão tem outra contagem de palavras
     * que o áudio (texto editado depois da geração), cai para uma proporção da duração do áudio.
     */
    fun revealedChars(plain: String, positionMs: Long): Int {
        val tokens = TOKEN.findAll(plain).toList()
        if (tokens.size == words.size) {
            val shown = revealedWords(positionMs)
            return if (shown == 0) 0 else tokens[shown - 1].range.last + 1
        }
        val total = words.last().endMs
        if (total <= 0) return plain.length
        val ratio = (positionMs.toDouble() / total).coerceIn(0.0, 1.0)
        val approx = (plain.length * ratio).toInt()
        // Não corta uma palavra ao meio: avança até o fim da palavra em que caiu.
        val end = plain.indexOf(' ', approx).takeIf { it >= 0 } ?: plain.length
        return if (ratio >= 1.0) plain.length else if (approx == 0) 0 else end
    }

    /** Este alinhamento seguido de [next], que começa [offsetMs] depois (duas entradas tocadas em sequência, bordão + frase). */
    fun followedBy(next: VoiceAlignment, offsetMs: Long): VoiceAlignment =
        VoiceAlignment(words + next.words.map { it.copy(startMs = it.startMs + offsetMs, endMs = it.endMs + offsetMs) })

    companion object {
        private val TOKEN = Regex("""\S+""")
        private val json = Json { ignoreUnknownKeys = true }

        /** Fronteira: JSON inválido, sem palavras, tempos fora de ordem ou palavra vazia = null. */
        fun parse(text: String): VoiceAlignment? {
            val dto = runCatching { json.decodeFromString<AlignmentDto>(text) }.getOrNull() ?: return null
            if (dto.words.isEmpty()) return null
            val words = dto.words.map { AlignedWord(it.w, (it.start * 1000).toLong(), (it.end * 1000).toLong()) }
            var last = 0L
            for (w in words) {
                if (w.text.isBlank() || w.startMs < last || w.endMs < w.startMs) return null
                last = w.startMs
            }
            return VoiceAlignment(words)
        }
    }
}

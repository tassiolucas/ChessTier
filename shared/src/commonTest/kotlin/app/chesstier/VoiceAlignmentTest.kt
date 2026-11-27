package app.chesstier

import app.chesstier.speech.pack.VoiceAlignment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Alinhamento do ElevenLabs (JSON ao lado do MP3) e a regra de revelar o balão palavra a palavra. */
class VoiceAlignmentTest {
    // Formato real do pacote da Sarah (tempos em segundos); só as palavras importam para o app.
    private val json = """
        {"id":"BORDAO.acerto.2","hash":"x","characters":["["],"characterStartTimesSeconds":[0.0],
         "words":[{"w":"Pulo","start":0.07,"end":0.4},{"w":"certeiro.","start":0.5,"end":1.1}],"durationMs":1400}
    """.trimIndent()

    private fun alignment() = assertNotNull(VoiceAlignment.parse(json))

    @Test
    fun parsesWordsInMilliseconds() {
        val a = alignment()
        assertEquals(listOf("Pulo", "certeiro."), a.words.map { it.text })
        assertEquals(70L, a.words[0].startMs)
        assertEquals(1100L, a.words[1].endMs)
    }

    @Test
    fun badJsonOrBrokenTimesAreRejected() {
        assertNull(VoiceAlignment.parse("not json"))
        assertNull(VoiceAlignment.parse("""{"words":[]}"""))
        assertNull(VoiceAlignment.parse("""{"words":[{"w":"a","start":2.0,"end":1.0}]}"""))
        assertNull(VoiceAlignment.parse("""{"words":[{"w":"a","start":1.0,"end":2.0},{"w":"b","start":0.5,"end":0.9}]}"""))
        assertNull(VoiceAlignment.parse("""{"words":[{"w":"","start":0.0,"end":1.0}]}"""))
    }

    @Test
    fun wordAppearsWhenItStartsAndNeverGoesBack() {
        val a = alignment()
        assertEquals(0, a.revealedWords(0))
        assertEquals(0, a.revealedWords(69))
        assertEquals(1, a.revealedWords(70))
        assertEquals(1, a.revealedWords(499))
        assertEquals(2, a.revealedWords(500))
        assertEquals(2, a.revealedWords(60_000))
    }

    @Test
    fun revealedCharsEndOnWordBoundaries() {
        val a = alignment()
        val plain = "Pulo certeiro."
        assertEquals(0, a.revealedChars(plain, 10))
        assertEquals(4, a.revealedChars(plain, 100))
        assertEquals(4, a.revealedChars(plain, 499))
        assertEquals(plain.length, a.revealedChars(plain, 500))
    }

    @Test
    fun revealKeepsTermMarksWholeAndSkipsExtraSpaces() {
        val a = VoiceAlignment.parse(
            """{"words":[{"w":"Cuide","start":0.0,"end":0.3},{"w":"do","start":0.4,"end":0.5},{"w":"centro","start":0.6,"end":1.0}]}""",
        )!!
        val plain = "Cuide  do centro"
        assertEquals(5, a.revealedChars(plain, 0))
        assertEquals(9, a.revealedChars(plain, 400))
        assertEquals(plain.length, a.revealedChars(plain, 600))
    }

    @Test
    fun whenTheTextHasADifferentWordCountItFallsBackToTheAudioDuration() {
        val a = alignment()
        val plain = "Pulo muito certeiro."
        assertEquals(0, a.revealedChars(plain, 0))
        assertEquals(plain.length, a.revealedChars(plain, 1100))
        val mid = a.revealedChars(plain, 550)
        assert(mid in 1 until plain.length) { "meio da fala = $mid" }
    }
}

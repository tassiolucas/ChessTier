package app.chesstier

import app.chesstier.coach.writer.TemplateWriter
import app.chesstier.speech.cleanForSpeech
import app.chesstier.speech.pack.VoicePackManifest
import app.chesstier.speech.pack.voiceLineHash
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Parity with the Python pipeline (#92/#100): same hash, same nameless rendering, same manifest shape. */
class VoicePackParityTest {
    @Test
    fun contractHashVector() {
        assertEquals(
            "c016c561956900daa92b5201ae6ff4c065d959af27e6a4a38a8b350f6ccd086b",
            voiceLineHash("sarah", 1, "Boa partida!"),
        )
    }

    private fun rendered(template: String) = cleanForSpeech(TemplateWriter.withoutVocative(template)!!)

    @Test
    fun realPhaelLinesRenderedWithoutNameMatchThePipelineText() {
        assertEquals("Tabuleiro pronto. Boa partida!", rendered("Tabuleiro pronto. Boa partida, {nome}!"))
        assertEquals("Pode pensar de novo. Sem pressa.", rendered("Pode pensar de novo, {nome}. Sem pressa."))
        assertEquals(
            "Partida retomada. Continuamos de onde paramos.",
            rendered("Partida retomada. Continuamos de onde paramos, {nome}."),
        )
    }

    @Test
    fun manifestInPipelineFormatParsesAndIgnoresUnknownFields() {
        assertEquals(1, VoicePackManifest.SCHEMA)
        val hash = voiceLineHash("raffi", 1, "Tabuleiro pronto. Boa partida!")
        val json = """{"schema":1,"coachId":"raffi","voiceVersion":1,"model":"tts-x","createdAt":"2026-11-07T00:00:00Z",
            "lines":{"$hash":{"text":"Tabuleiro pronto. Boa partida!","intent":"start","key":"k1","kind":"phrase","bytes":12345,"durationMs":2100}}}"""
        val manifest = assertNotNull(VoicePackManifest.parse(json, "raffi", 1))
        assertEquals(2100L, manifest.lines[hash])
        assertTrue(manifest.lines.size == 1)
    }
}

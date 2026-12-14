package app.chesstier

import app.chesstier.assets.R2Hosts
import app.chesstier.speech.pack.SARAH_VOICE_VERSION
import app.chesstier.speech.pack.iosVoicePackConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #922 (AC-VOZ-01, AC-VOZ-06): no iOS o pacote da Sarah vem da R2; baseUrl vazio deixava o app mudo (só texto). */
class IosVoicePackConfigTest {
    @Test
    fun acVoz06_iosBaixaOPacoteDaSarahDaR2() {
        val config = iosVoicePackConfig()
        assertTrue(config.enabled, "baseUrl vazio = sem pacote = Sarah muda no iPhone")
        assertEquals(R2Hosts.CURRENT, config.baseUrl)
        assertEquals(setOf("sarah"), config.packCoaches)
        assertEquals(SARAH_VOICE_VERSION, config.versionOf("sarah"))
    }
}

package app.chesstier

import app.chesstier.config.AppConfigDefaults
import app.chesstier.config.LocalAppConfig
import app.chesstier.config.platformAppConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AppConfigTest {
    @Test
    fun localDefaultsAndOverrides() {
        val cfg = LocalAppConfig()
        assertEquals("gemini-2.5-flash-lite", cfg.string(AppConfigDefaults.LLM_MODEL))
        assertFalse(cfg.bool(AppConfigDefaults.LLM_ENABLED))
        assertEquals(250L, cfg.long(AppConfigDefaults.ANALYSIS_MOVETIME_MS))
        assertEquals("", cfg.string("chave_inexistente"))
        assertEquals("x", LocalAppConfig(mapOf(AppConfigDefaults.CONFIG_TEST to "x")).string(AppConfigDefaults.CONFIG_TEST))
    }

    @Test
    fun withoutFirebaseThePlatformConfigIsLocal() {
        assertEquals("local", platformAppConfig().source)
    }
}

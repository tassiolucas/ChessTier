package app.chesstier.config

/**
 * Chaves de configuração (modelo da LLM, kill switches, limites).
 * No Android com Firebase vem do Remote Config; sem Firebase (desktop, testes, build sem
 * google-services.json) usa os padrões locais.
 */
interface AppConfig {
    val source: String
    fun string(key: String): String
    fun bool(key: String): Boolean = string(key).equals("true", ignoreCase = true)
    fun long(key: String): Long = string(key).toLongOrNull() ?: AppConfigDefaults.values[key]?.toLongOrNull() ?: 0L
    /** Busca valores novos (Remote Config). Retorna true se algo mudou. */
    suspend fun refresh(): Boolean = false
}

object AppConfigDefaults {
    const val LLM_MODEL = "coach_llm_model"
    const val LLM_ENABLED = "coach_llm_enabled"
    const val NEURAL_VOICE_ENABLED = "coach_neural_voice_enabled"
    const val ANALYSIS_MOVETIME_MS = "analysis_movetime_ms"
    const val CONFIG_TEST = "config_test"

    val values: Map<String, String> = mapOf(
        LLM_MODEL to "gemini-2.5-flash-lite",
        LLM_ENABLED to "false",
        NEURAL_VOICE_ENABLED to "false",
        ANALYSIS_MOVETIME_MS to "250",
        CONFIG_TEST to "local",
    )
}

class LocalAppConfig(private val overrides: Map<String, String> = emptyMap()) : AppConfig {
    override val source = "local"
    override fun string(key: String): String = overrides[key] ?: AppConfigDefaults.values[key] ?: ""
}

/** Configuração da plataforma (Remote Config quando o Firebase estiver ativo). */
expect fun platformAppConfig(): AppConfig

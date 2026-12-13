package app.chesstier.speech.pack

import app.chesstier.assets.R2Hosts

/** O pacote de voz da Sarah: nenhum tutor usa o TTS (#643, AC-VOZ-17), então todo app precisa do pacote (AC-VOZ-01, AC-VOZ-06). */
fun sarahVoicePackConfig(baseUrl: String): VoicePackConfig =
    VoicePackConfig(baseUrl = baseUrl, voiceVersions = mapOf("sarah" to SARAH_VOICE_VERSION), packCoaches = setOf("sarah"))

/** iOS (#922): o mesmo host público da R2 do Android (`BuildConfig.VOICE_BASE_URL`). Com baseUrl vazio o pacote nunca era baixado. */
fun iosVoicePackConfig(): VoicePackConfig = sarahVoicePackConfig(baseUrl = R2Hosts.CURRENT)

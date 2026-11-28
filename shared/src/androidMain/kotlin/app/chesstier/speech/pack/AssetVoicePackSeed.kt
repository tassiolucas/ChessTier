package app.chesstier.speech.pack

import android.content.res.AssetManager

/**
 * O pacote inicial de voz dentro do APK (`assets/<root>/<coach>/<versão>/…`): clipes das primeiras telas, para nunca dependerem da rede.
 * Os nomes são os do cache ([FileVoicePackStore]); a lista é lida uma vez.
 */
class AssetVoicePackSeed(private val assets: AssetManager, private val root: String = ROOT) : VoicePackSeed {
    override val names: Set<String> by lazy {
        runCatching {
            assets.list(root).orEmpty().flatMap { coach ->
                assets.list("$root/$coach").orEmpty().flatMap { version ->
                    assets.list("$root/$coach/$version").orEmpty().map { "$coach/$version/$it" }
                }
            }.toSet()
        }.getOrDefault(emptySet())
    }

    override fun read(name: String): ByteArray? =
        runCatching { assets.open("$root/$name").use { it.readBytes() } }.getOrNull()

    companion object {
        const val ROOT = "voz-inicial"
    }
}

package app.chesstier.assets

import app.chesstier.data.KeyValueStore

/** Onde o conteúdo pesado (redes do motor, voz, vídeo, pacotes) pode baixar. AC-REL-11. */
enum class HeavyDownloadMode(val id: String) {
    WifiOnly("wifi"),
    WifiAndMobile("wifi+mobile"),
}

/** Download preference (AC-REL-11): heavy content downloads only on Wi-Fi unless the user allows mobile data in Options. */
class AssetSettings(private val store: KeyValueStore) {
    var mode: HeavyDownloadMode
        get() = HeavyDownloadMode.entries.firstOrNull { it.id == store.getString(KEY) } ?: HeavyDownloadMode.WifiOnly
        set(value) = store.putString(KEY, value.id)

    var wifiOnly: Boolean
        get() = mode == HeavyDownloadMode.WifiOnly
        set(value) { mode = if (value) HeavyDownloadMode.WifiOnly else HeavyDownloadMode.WifiAndMobile }

    private companion object { const val KEY = "assets.heavyMode.v1" }
}

/** One rule for every heavy download: allowed on Wi-Fi, or anywhere if the user chose "Wi-Fi e dados móveis". */
class HeavyDownloadGate(private val settings: AssetSettings, private val onWifi: () -> Boolean) {
    val allowed: Boolean get() = !settings.wifiOnly || onWifi()
}

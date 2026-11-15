package app.chesstier.assets

import app.chesstier.data.KeyValueStore

/** Download preference (#311): free on any network by default; "Wi-Fi only" is an opt-in in Options. */
class AssetSettings(private val store: KeyValueStore) {
    var wifiOnly: Boolean
        get() = store.getString(KEY) == "true"
        set(value) = store.putString(KEY, value.toString())

    private companion object { const val KEY = "assets.wifiOnly.v1" }
}

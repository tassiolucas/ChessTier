package app.chesstier.data

import platform.Foundation.NSUserDefaults

class UserDefaultsStore(private val prefix: String = "chesstier.") : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun getString(key: String): String? = defaults.stringForKey(prefix + key)

    override fun putString(key: String, value: String) {
        defaults.setObject(value, forKey = prefix + key)
    }
}

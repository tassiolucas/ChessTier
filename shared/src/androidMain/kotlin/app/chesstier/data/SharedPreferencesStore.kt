package app.chesstier.data

import android.content.Context

class SharedPreferencesStore(context: Context, name: String = "chesstier") : KeyValueStore {
    private val prefs = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    // #653: commit() bloqueia até o disco; apply() é assíncrono e o force-stop logo após o HOME o perdia.
    override fun putStringDurable(key: String, value: String) {
        prefs.edit().putString(key, value).commit()
    }
}

package app.chesstier.data

/** Armazenamento chave/valor simples por plataforma (SharedPreferences, NSUserDefaults…). */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)

    /** Grava de forma síncrona: ao voltar, o valor já está em disco (ON_STOP, onde o processo pode morrer). */
    fun putStringDurable(key: String, value: String) = putString(key, value)
}

class InMemoryKeyValueStore : KeyValueStore {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) {
        map[key] = value
    }
}

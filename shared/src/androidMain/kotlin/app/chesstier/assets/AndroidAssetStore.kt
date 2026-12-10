package app.chesstier.assets

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.chesstier.data.SharedPreferencesStore
import app.chesstier.engine.EngineNets
import io.ktor.client.HttpClient
import java.io.File

/** Wi-Fi (or Ethernet) that is not metered: a hotspot or a metered Wi-Fi counts as mobile data (AC-REL-11). */
fun androidOnWifi(context: Context): () -> Boolean {
    val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    return {
        val caps = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
            (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }
}

/** The one gate of every heavy download on this device, reading the saved option at download time. */
fun androidHeavyGate(context: Context): HeavyDownloadGate =
    HeavyDownloadGate(AssetSettings(SharedPreferencesStore(context)), androidOnWifi(context))

/** Public read-only URLs only (#311); "Wi-Fi only" is read at download time from the saved option. */
fun androidAssetStore(context: Context): AssetStore {
    val settings = AssetSettings(SharedPreferencesStore(context))
    return PackAssetStore(
        source = KtorAssetSource(HttpClient()),
        disk = FileAssetDisk(File(context.cacheDir, "assets")),
        wifiOnly = { settings.wifiOnly },
        onWifi = androidOnWifi(context),
    )
}

/** Engine nets (#509) live in filesDir, not cacheDir: the system must not evict a 65 MB download. */
fun androidEngineNets(context: Context): EngineNets {
    val settings = AssetSettings(SharedPreferencesStore(context))
    return EngineNets(
        source = KtorAssetSource(HttpClient()),
        disk = FileAssetDisk(File(context.filesDir, "engine-nets")),
        wifiOnly = { settings.wifiOnly },
        onWifi = androidOnWifi(context),
    )
}

/** Academy training packs (AC-ACA-03): R2 by assets.json, sha256 checked; in filesDir so a good copy survives offline. */
fun androidTrainingPackRepository(context: Context, embedded: EmbeddedTrainingPacks): TrainingPackRepository {
    val settings = AssetSettings(SharedPreferencesStore(context))
    return TrainingPackRepository(
        source = KtorAssetSource(HttpClient()),
        disk = FileAssetDisk(File(context.filesDir, "training-packs")),
        embedded = embedded,
        wifiOnly = { settings.wifiOnly },
        onWifi = androidOnWifi(context),
    )
}

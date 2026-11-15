package app.chesstier.assets

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.chesstier.data.SharedPreferencesStore
import io.ktor.client.HttpClient
import java.io.File

/** Public read-only URLs only (#311); "Wi-Fi only" is read at download time from the saved option. */
fun androidAssetStore(context: Context): AssetStore {
    val settings = AssetSettings(SharedPreferencesStore(context))
    val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    return PackAssetStore(
        source = KtorAssetSource(HttpClient()),
        disk = FileAssetDisk(File(context.cacheDir, "assets")),
        wifiOnly = { settings.wifiOnly },
        onWifi = { connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true },
    )
}

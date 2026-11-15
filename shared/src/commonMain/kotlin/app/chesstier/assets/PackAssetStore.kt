package app.chesstier.assets

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class PackAssetStore(source: AssetSource, disk: AssetDisk, wifiOnly: () -> Boolean, onWifi: () -> Boolean) : AssetStore {
    override val progress: StateFlow<Float> = MutableStateFlow(0f)
    override fun cachedPath(path: String): String? = null
    override suspend fun ensurePack(tutorId: String): PackResult = PackResult.Failed("not implemented")
    override suspend fun clear() = Unit
}

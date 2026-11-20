package app.chesstier.assets

import io.ktor.client.HttpClient
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** #476: the real app stack (KtorAssetSource + PackAssetStore + FileAssetDisk) against the real R2. Opt-in: CHESSTIER_R2_LIVE=1. */
class PackAssetStoreLiveR2Test {
    @Test
    fun `sarah intro downloads and verifies from the real R2`() = runBlocking {
        if (System.getenv("CHESSTIER_R2_LIVE") != "1") return@runBlocking
        val dir = Files.createTempDirectory("r2live").toFile()
        try {
            val store = PackAssetStore(KtorAssetSource(HttpClient()), FileAssetDisk(File(dir, "assets")), { false }, { true })
            val started = System.nanoTime()
            val result = store.ensurePack("sarah")
            println("R2LIVE ensurePack=$result in ${(System.nanoTime() - started) / 1_000_000} ms")
            assertEquals(PackResult.Ready, result)
            val path = assertNotNull(store.cachedPath("v1/sarah/intro.mp4"))
            assertEquals(6_889_384L, File(path).length())
            assertTrue(File(path).readBytes().let(::sha256Hex) == "7a19b1c381c8bb54968a6454f448e1970f67cd5d5c06844e4761f72a4e5f3649")
        } finally { dir.deleteRecursively() }
    }
}

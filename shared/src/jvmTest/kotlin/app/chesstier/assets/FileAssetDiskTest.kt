package app.chesstier.assets

import app.chesstier.data.InMemoryKeyValueStore
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class FileAssetDiskTest {
    private val root = Files.createTempDirectory("assets").toFile()
    private val disk = FileAssetDisk(root)

    @Test fun pureKotlinSha256MatchesTheJdkIncludingPaddingEdges() {
        for (size in listOf(0, 1, 55, 56, 63, 64, 65, 1000)) {
            val bytes = ByteArray(size) { (it * 7).toByte() }
            val expected = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            assertEquals(expected, sha256Hex(bytes), "size $size")
        }
    }

    @Test fun partIsInvisibleUntilCommittedAndSurvivesAsResumePoint() {
        disk.appendPart("v1/a/x.bin", byteArrayOf(1, 2, 3))
        assertEquals(3L, disk.partSize("v1/a/x.bin"))
        assertNull(disk.finalPath("v1/a/x.bin"))
        assertEquals(sha256Hex(byteArrayOf(1, 2, 3)), disk.sha256OfPart("v1/a/x.bin"))
        disk.commit("v1/a/x.bin")
        assertEquals(0L, disk.partSize("v1/a/x.bin"))
        assertEquals(listOf<Byte>(1, 2, 3), java.io.File(disk.finalPath("v1/a/x.bin")!!).readBytes().toList())
        disk.clear()
        assertFalse(root.exists())
    }

    // AC-REL-11: o padrão virou "só Wi-Fi"; dados móveis só depois de o usuário liberar.
    @Test fun downloadIsWifiOnlyUntilTheUserAllowsMobileData() {
        val settings = AssetSettings(InMemoryKeyValueStore())
        assertEquals(true, settings.wifiOnly)
        settings.wifiOnly = false
        assertFalse(settings.wifiOnly)
    }
}

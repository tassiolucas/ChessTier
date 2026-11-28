package app.chesstier.assets

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val SHA_A = "7a19b1c381c8bb54968a6454f448e1970f67cd5d5c06844e4761f72a4e5f3649"
private const val SHA_B = "3afa74fcfd6100df851c3b18ca255acd9d68c31c7c74cb02b2d5236ffd610ed6"

/** The shape the live R2 `assets.json` has: a tutor pack next to a tablebase pack whose "tutor" is null (#476). */
private val LIVE_SHAPE = """
{"version":1,"updated":"2026-11-16","base":"https://r2.test/","packs":{
 "sarah":{"tutor":"sarah","files":[{"path":"v1/sarah/intro.mp4","kind":"video","size":6889384,"sha256":"$SHA_A"}]},
 "tablebase-34":{"tutor":null,"files":[{"path":"v1/tablebase/syzygy-34/KBBvK.rtbw","kind":"tablebase","size":58000,"sha256":"$SHA_B"}]}},
 "training":{}}
""".trimIndent()

class AssetManifestTest {
    @Test
    fun `a pack without a tutor does not make the whole manifest unreadable`() {
        val m = assertNotNull(AssetManifest.parse(LIVE_SHAPE))
        assertEquals(setOf("sarah", "tablebase-34"), m.packs.keys)
        assertNull(m.packs.getValue("tablebase-34").tutor)
    }

    @Test
    fun `the tutor pack downloads even though a non-tutor pack is in the manifest`() = runTest {
        val body = "0123456789".encodeToByteArray()
        val manifest = LIVE_SHAPE.replace("6889384", "10").replace(SHA_A, sha256Hex(body))
        val store = PackAssetStore(FakeSource(manifest = manifest, body = body), FakeDisk(), { false }, { true })
        assertEquals(PackResult.Ready, store.ensurePack("sarah"))
        assertNotNull(store.cachedPath("v1/sarah/intro.mp4"))
    }
}

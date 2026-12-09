package app.chesstier.assets

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** AC-ACA-03: o treino baixa os pacotes do R2 pelo assets.json e um pacote embutido funciona offline. */

private const val BIRD_PATH = "v1/training/openings/bird.json"

private fun bird(title: String) =
    """{"schema":1,"id":"bird","title":"$title","phase":"opening","eloMin":1000,"eloMax":1799,"side":"white","eco":"A03","intro":{"why":"O peão de f4 controla e5 e prepara um ataque no flanco do rei, mas deixa o rei branco um pouco exposto na diagonal h4–e1.","plan":"Jogar Cf3, e3 e Be2, controlar e5 e atacar o flanco do rei com Ce5 e g4."},"lines":[{"id":"principal","name":"Abertura Bird","moves":[{"san":"f4","why":"O peão controla e5 e prepara um ataque no flanco do rei, ao custo de enfraquecer a diagonal do rei branco.","plan":"Controlar e5 e montar uma estrutura flexível, com Cf3, e3 e o bispo em e2.","tags":["controle de e5","flanco do rei"],"reply":"As Pretas costumam ocupar o centro com d5."},{"san":"d5"},{"san":"Nf3","why":"O cavalo desenvolve, reforça o controle de e5 e protege o rei na diagonal h4–e1.","plan":"Desenvolver as peças e preparar o roque curto.","tags":["desenvolvimento","segurança do rei"],"reply":"As Pretas desenvolvem o cavalo com Cf6."},{"san":"Nf6"},{"san":"e3","why":"O peão sustenta f4 e abre a diagonal do bispo de f1.","plan":"Desenvolver o bispo, roquear e depois levar o cavalo a e5.","tags":["estrutura","desenvolvimento"],"reply":"As Pretas costumam fianquetar o bispo, jogando g6."}]}]}"""

private fun manifestFor(track: String, id: String, body: ByteArray, sha: String = sha256Hex(body)) =
    """{"version":1,"base":"https://x.test/","packs":{},"training":{"$track/$id":{"version":2,"path":"v1/training/$track/$id.json","size":${body.size},"sha256":"$sha"}}}"""

private class R2(var manifest: String?, var body: ByteArray) : AssetSource {
    var fetches = 0
    override suspend fun manifest() = manifest
    override suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean {
        fetches++; sink.begin(resumed = false); sink.write(body); return true
    }
}

class TrainingPackLibraryTest {
    private val embedded = EmbeddedTrainingPacks { t, i -> if (i == "bird") bird("Bird embutida") else if (t == "endgames" && i == "so-embutido") bird("Final embutido") else null }
    private fun library(src: AssetSource, disk: FakeDisk = FakeDisk()) =
        TrainingPackLibrary(TrainingPackRepository(src, disk, embedded, { false }, { true }), embedded)

    @Test fun `AC-ACA-03 downloads the pack from R2 in each of the three tracks`() = runTest {
        for (track in listOf("openings", "middlegame", "endgames")) {
            val body = bird("Bird do R2 $track").encodeToByteArray()
            val src = R2(manifestFor(track, "bird", body), body)
            assertEquals("Bird do R2 $track", library(src).pack(track, "bird")?.title, "faixa $track")
            assertEquals(1, src.fetches, "faixa $track baixou do R2")
        }
    }

    @Test fun `AC-ACA-03 second open reads the verified cache without downloading again`() = runTest {
        val body = bird("Bird do R2").encodeToByteArray(); val src = R2(manifestFor("openings", "bird", body), body)
        val lib = library(src); lib.pack("openings", "bird"); lib.pack("openings", "bird")
        assertEquals(1, src.fetches)
    }

    @Test fun `AC-ACA-03 offline with an older cached copy plays the cached copy, not the embedded`() = runTest {
        val body = bird("Bird em cache").encodeToByteArray(); val disk = FakeDisk(); val src = R2(manifestFor("openings", "bird", body), body)
        library(src, disk).pack("openings", "bird"); src.manifest = null
        assertEquals("Bird em cache", library(src, disk).pack("openings", "bird")?.title)
    }

    @Test fun `AC-ACA-03 offline with no cache falls back to the embedded pack`() = runTest {
        assertEquals("Bird embutida", library(R2(null, ByteArray(0))).pack("openings", "bird")?.title)
        assertEquals("Final embutido", library(R2(null, ByteArray(0))).pack("endgames", "so-embutido")?.title)
    }

    @Test fun `AC-ACA-03 a download with the wrong sha256 is rejected and the embedded pack is used`() = runTest {
        val body = bird("Bird adulterada").encodeToByteArray()
        val lib = library(R2(manifestFor("openings", "bird", body, sha = "0".repeat(64)), body))
        assertEquals("Bird embutida", lib.pack("openings", "bird")?.title)
    }

    @Test fun `AC-ACA-03 a downloaded pack that fails the content check falls back to the embedded pack`() = runTest {
        val body = """{"schema":1,"id":"bird"}""".encodeToByteArray()
        assertEquals("Bird embutida", library(R2(manifestFor("openings", "bird", body), body)).pack("openings", "bird")?.title)
    }

    @Test fun `AC-ACA-03 a pack that exists nowhere is null, never a crash`() = runTest {
        assertNull(library(R2(null, ByteArray(0))).pack("openings", "inexistente"))
        assertNotNull(library(R2(null, ByteArray(0))).pack("openings", "bird"))
    }
}

package app.chesstier

import app.chesstier.speech.pack.sha256Hex
import kotlin.test.Test
import kotlin.test.assertEquals

/** Vectors computed with Python hashlib; cover the padding boundaries (55/56/63/64/65 bytes) and UTF-8. */
class Sha256EdgeVectorsTest {
    private fun sha(s: String) = sha256Hex(s.encodeToByteArray())

    @Test
    fun paddingBoundaries() {
        assertEquals("9f4390f8d30c2dd92ec9f095b65e2b9ae9b0a925a5258e241c9f1e910f734318", sha("a".repeat(55)))
        assertEquals("b35439a4ac6f0948b6d6f9e3c6af0f5f590ce20f1bde7090ef7970686ec6738a", sha("a".repeat(56)))
        assertEquals("7d3e74a05d7db15bce4ad9ec0658ea98e3f06eeecf16b4c6fff2da457ddc2f34", sha("a".repeat(63)))
        assertEquals("ffe054fe7ae0cb6dc65c3af9b61d5209f439851db43d0ba5997337df154668eb", sha("a".repeat(64)))
        assertEquals("635361c48bb9eab14198e76ea8ab7f1a41685d6ad62aa9146d301d4f17eb0ae0", sha("a".repeat(65)))
        assertEquals("c2a908d98f5df987ade41b5fce213067efbcc21ef2240212a41e54b5e7c28ae5", sha("a".repeat(200)))
    }

    @Test
    fun nistTwoBlockMessage() {
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            sha("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq"),
        )
    }

    @Test
    fun utf8AccentsAndMultibyte() {
        assertEquals("df62983b87b3e6c7b30972e13df6325d0e56dd5afd9c3696c8b5d82ad31d6e4e", sha("A\u00e7\u00e3o \u00e9 li\u00e7\u00e3o, cora\u00e7\u00e3o!"))
        assertEquals("78de0c4aef4dafac1f1b0987a08a9b86d392547df179ec9328db9433c0cf2a7c", sha("\u20ac\uD83D\uDE00x"))
    }
}

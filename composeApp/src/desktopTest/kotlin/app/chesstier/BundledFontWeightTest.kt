package app.chesstier

import java.io.File
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Penpot weights need real static faces, not a neighbouring weight standing in (issue #239). */
class BundledFontWeightTest {
    private val fontDir = File("src/commonMain/composeResources/font")

    private class Sfnt(val tables: Map<String, Int>, val bytes: ByteBuffer) {
        fun weightClass(): Int = bytes.getShort(tables.getValue("OS/2") + 4).toInt()
    }

    private fun load(name: String): Sfnt {
        val file = File(fontDir, name)
        assertTrue(file.isFile, "missing bundled font $name")
        val buf = ByteBuffer.wrap(file.readBytes())
        val count = buf.getShort(4).toInt()
        val tables = (0 until count).associate { i ->
            val rec = 12 + i * 16
            val tag = String(ByteArray(4) { buf.get(rec + it) }, Charsets.US_ASCII)
            tag to buf.getInt(rec + 8)
        }
        return Sfnt(tables, buf)
    }

    @Test
    fun newsreaderMediumIsAStaticWeight500Face() {
        val font = load("newsreader_medium.ttf")
        assertEquals(500, font.weightClass())
        assertFalse("fvar" in font.tables, "must be a static instance")
    }

    @Test
    fun archivoBoldIsAStaticWeight700Face() {
        val font = load("archivo_condensed_bold.ttf")
        assertEquals(700, font.weightClass())
        assertFalse("fvar" in font.tables, "must be a static instance")
    }
}

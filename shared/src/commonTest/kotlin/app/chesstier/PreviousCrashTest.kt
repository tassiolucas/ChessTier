package app.chesstier

import app.chesstier.platform.CrashStore
import app.chesstier.platform.PreviousCrash
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AC-REL-14: na abertura seguinte a um crash o app mostra o texto gravado; "Continuar" apaga o arquivo. */
class PreviousCrashTest {
    private class FakeStore(var text: String?) : CrashStore {
        var clears = 0
        override fun read() = text
        override fun clear() { clears++; text = null }
    }

    @Test fun AC_REL_14_com_arquivo_mostra_o_texto() {
        assertEquals("CRASH [kotlin] boom", PreviousCrash(FakeStore("CRASH [kotlin] boom")).report)
    }

    @Test fun AC_REL_14_sem_arquivo_nao_mostra_tela() {
        assertNull(PreviousCrash(FakeStore(null)).report)
    }

    @Test fun AC_REL_14_arquivo_vazio_nao_mostra_tela() {
        assertNull(PreviousCrash(FakeStore("  \n")).report)
    }

    @Test fun AC_REL_14_continuar_apaga_e_a_proxima_abertura_nao_mostra() {
        val store = FakeStore("CRASH x")
        PreviousCrash(store).dismiss()
        assertEquals(1, store.clears)
        assertNull(PreviousCrash(store).report)
    }
}

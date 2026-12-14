package app.chesstier

import app.chesstier.platform.formatCrashReport
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertTrue

/** AC-REL-14: o app que fecha sozinho no iPhone deixa a exceção no log e em crash-last.txt, com origem, mensagem e causa. */
class CrashReportTest {
    @Test fun carrega_origem_tipo_e_mensagem() {
        val text = formatCrashReport("kotlin-nao-tratada", IllegalStateException("pacote sem vídeo"))
        assertContains(text, "CRASH [kotlin-nao-tratada]")
        assertContains(text, "IllegalStateException: pacote sem vídeo")
    }

    @Test fun inclui_a_cadeia_de_causas() {
        val text = formatCrashReport("coroutine", RuntimeException("falhou ao abrir", IllegalArgumentException("json inválido")))
        assertContains(text, "Caused by: IllegalArgumentException: json inválido")
    }

    @Test fun excecao_sem_mensagem_nao_quebra() {
        assertContains(formatCrashReport("nsexception", IllegalStateException()), "IllegalStateException")
    }

    @Test fun relatorio_enorme_e_cortado() {
        val text = formatCrashReport("x", RuntimeException("m".repeat(50_000)))
        assertTrue(text.length < 8_100)
        assertContains(text, "[cortado]")
    }
}

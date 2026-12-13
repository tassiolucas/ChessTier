package app.chesstier.speech

import app.chesstier.platform.logInfo
import app.chesstier.speech.pack.VOICE_TAG
import kotlin.concurrent.Volatile
import kotlin.time.TimeSource

/**
 * Carimbos de tempo entre o toque da pessoa e a próxima fala (AC-VOZ-05: a fala seguinte começa em até 300 ms do corte).
 * Cada etapa vira uma linha `tempo <etapa> acao=<toque> dt=<ms desde o toque>` no log `ChessTier/Voice`; o `check-voz-log.sh`
 * lê essas linhas e mostra em qual passo os ms entram:
 * `toque` (a pessoa tocou) → `espera` (a espera mínima da legenda acabou: só aparece se havia espera; AC-VOZ-14, limite 300 ms) → `corte` (a fila parou o áudio) → `posicao` (a nova posição está montada) → `pedido` (a tela pediu a
 * fala nova) → `fala` (a fila escolheu o motor) → `play` (o clipe começou). Etapas sem toque pendente não escrevem nada.
 *
 * Custo: dois campos voláteis e uma linha de log por etapa; nada é medido nem escrito fora da janela de [WINDOW_MS] depois de um toque.
 */
object VoiceTrace {
    const val TOQUE = "toque"
    const val ESPERA = "espera"
    const val CORTE = "corte"
    const val POSICAO = "posicao"
    const val PEDIDO = "pedido"
    const val FALA = "fala"
    const val PLAY = "play"

    /** Depois deste prazo o toque está velho: a fala seguinte não tem mais ligação com ele. */
    const val WINDOW_MS = 10_000L

    private val origin = TimeSource.Monotonic.markNow()

    /** Relógio em ms; os testes trocam por um virtual. */
    @Volatile var clock: () -> Long = { origin.elapsedNow().inWholeMilliseconds }

    /** Destino das linhas; os testes trocam para ler. */
    @Volatile var sink: (String) -> Unit = { logInfo(it, VOICE_TAG) }

    @Volatile private var tappedAt = NONE
    @Volatile private var action = ""

    /** A pessoa tocou ([acao]: proxima-posicao, lance, dica...). Abre a janela e zera a anterior. */
    fun tap(acao: String) {
        action = acao
        tappedAt = clock()
        sink("tempo $TOQUE acao=$acao dt=0")
    }

    /** Uma etapa depois do toque; [fim] fecha a janela (o clipe já tocou: as falas seguintes da sequência não contam). */
    fun stage(name: String, fim: Boolean = false) {
        val start = tappedAt
        if (start == NONE) return
        val dt = clock() - start
        if (dt > WINDOW_MS) { tappedAt = NONE; return }
        sink("tempo $name acao=$action dt=$dt")
        if (fim) tappedAt = NONE
    }

    /** Volta ao relógio e ao log de verdade (os testes trocam os dois). */
    fun reset() {
        clock = { origin.elapsedNow().inWholeMilliseconds }
        sink = { logInfo(it, VOICE_TAG) }
        tappedAt = NONE
    }

    private const val NONE = Long.MIN_VALUE
}

package app.chesstier.analysis

import app.chesstier.engine.EngineNets
import app.chesstier.engine.NetResult
import app.chesstier.engine.OnDemandNetEngine
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Por que a análise ainda não saiu; quem mostra a mensagem (revisão, #834) combina por este tipo, sem texto próprio aqui. */
enum class AnalysisUnavailableReason {
    /** A rede do motor está baixando (ou o download acabou de ser pedido). */
    DOWNLOADING_ENGINE,

    /** Opção "só Wi-Fi" ligada e sem Wi-Fi: nada foi baixado. */
    WAITING_WIFI,

    /** Sem rede ou manifesto inalcançável; a próxima análise tenta de novo. */
    OFFLINE,
}

/** Lançada por [AnalysisEngine.analyse] quando o motor ainda não pode analisar por falta da rede. */
class AnalysisUnavailableException(val reason: AnalysisUnavailableReason) :
    Exception("Análise indisponível: $reason")

/** Estado do motor de análise: pronto, ou indisponível pelo [reason]. */
sealed interface AnalysisAvailability {
    data object Ready : AnalysisAvailability
    data class Unavailable(val reason: AnalysisUnavailableReason) : AnalysisAvailability
}

/** Motor de análise que pode estar indisponível por um tempo (rede baixando); a [AnalysisQueue] repassa o estado a quem observa. */
interface AvailabilityAwareEngine {
    val availability: StateFlow<AnalysisAvailability>
}

/**
 * Garante as redes de [keys] antes de deixar [delegate] analisar. Sem elas no cache, pede o download ao mesmo [EngineNets]
 * do motor adversário (mesma opção Wi-Fi ou dados móveis, e a trava de lá impede baixar duas vezes ao mesmo tempo)
 * e responde [AnalysisUnavailableException] até chegarem; chegando, o estado vira [AnalysisAvailability.Ready] e a análise roda (#842).
 */
class NetBackedAnalysisEngine(
    private val delegate: AnalysisEngine,
    private val nets: EngineNets,
    private val keys: () -> List<String>,
    private val scope: CoroutineScope,
    private val log: (String) -> Unit = { logInfo(it, OnDemandNetEngine.ENGINE_LOG_TAG) },
) : AnalysisEngine, AvailabilityAwareEngine {
    override val name: String get() = delegate.name
    private val _availability = MutableStateFlow<AnalysisAvailability>(AnalysisAvailability.Ready)
    override val availability: StateFlow<AnalysisAvailability> = _availability
    private var download: Job? = null

    override suspend fun stop() = delegate.stop()

    override fun newRound() = delegate.newRound()

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        val needed = keys()
        if (!nets.allCached(needed)) {
            requestDownload(needed)
            throw AnalysisUnavailableException(
                (_availability.value as? AnalysisAvailability.Unavailable)?.reason ?: AnalysisUnavailableReason.DOWNLOADING_ENGINE,
            )
        }
        _availability.value = AnalysisAvailability.Ready
        return delegate.analyse(fen, multiPv, movetimeMs)
    }

    private fun requestDownload(needed: List<String>) {
        if (download?.isActive == true) return
        val names = needed.filter { nets.cachedPath(it) == null }.joinToString()
        log("analista sem rede $names: pedindo o download")
        _availability.value = AnalysisAvailability.Unavailable(AnalysisUnavailableReason.DOWNLOADING_ENGINE)
        download = scope.launch {
            when (val r = nets.ensure(needed)) {
                NetResult.Ready -> { log("analista: rede pronta $names"); _availability.value = AnalysisAvailability.Ready }
                NetResult.WaitingForWifi -> {
                    log("analista: aguardando wifi $names (Opções: Wi-Fi e dados móveis)")
                    _availability.value = AnalysisAvailability.Unavailable(AnalysisUnavailableReason.WAITING_WIFI)
                }
                is NetResult.Failed -> {
                    log("analista: rede falhou $names: ${r.reason}")
                    _availability.value = AnalysisAvailability.Unavailable(AnalysisUnavailableReason.OFFLINE)
                }
            }
        }
    }
}

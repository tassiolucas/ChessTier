package app.chesstier.data

import app.chesstier.game.TimeControl
import app.chesstier.chess.ChessGame
import app.chesstier.chess.replayMoves
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A última partida, salva a cada lance para ser retomada ao abrir Jogar.
 *
 * [movesUci] inclui um lance do oponente ainda não executado no tabuleiro físico:
 * ao retomar, os LEDs pedem para completar esse lance junto com o resto da posição.
 */
@Serializable
data class ActiveGameSession(
    val version: Int = VERSION,
    val startFen: String = ChessGame.STARTING_FEN,
    val movesUci: List<String> = emptyList(),
    /** "WHITE" ou "BLACK" (enum PlayerColor). */
    val userColor: String = "WHITE",
    /** "Normal" ou "Rotated" (enum BoardOrientation). */
    val orientation: String = "Normal",
    val engineElo: Int = 1500,
    val opponentName: String = "Oponente",
    val coachId: String = "",
    val finished: Boolean = false,
    val result: String? = null,
    val resultReason: String? = null,
    val savedAt: Long = 0,
    /** Tempo restante em ms de cada lado; null em partidas salvas antes do relogio. */
    val clockWhiteMs: Long? = null,
    val clockBlackMs: Long? = null,
    /** Oponente do roteiro (define o controle de tempo ao retomar); null em partidas livres e antigas. */
    val opponentId: String? = null,
    /** Modo do relógio (#653): "RISING" (crescente, sem derrota por tempo) ou "TIMED"; null em partidas salvas antes. */
    val clockMode: String? = null,
    val clockInitialMs: Long? = null,
    val clockIncrementMs: Long? = null,
    /**
     * Partida livre (#269): o tipo de motor escolhido (enum EngineKind); null = partida valendo Elo (jornada, desafio, antigas).
     * Sem isto, retomar depois de matar o processo transformava a livre em partida valendo.
     */
    val freeEngine: String? = null,
) {
    /**
     * Controle de tempo salvo na sessão. [legacy] vale só quando o modo não foi gravado (sessão antiga).
     * Sem relógio devolve null (crescente); com relógio, o tempo salvo de cada lado segue valendo
     * sem descontar o tempo em que o app ficou fechado.
     */
    fun savedTimeControl(legacy: () -> TimeControl?): TimeControl? = when (clockMode) {
        "RISING" -> null
        "TIMED" -> {
            val initial = clockInitialMs?.takeIf { it > 0 }
            if (initial == null) legacy() else TimeControl(initial, (clockIncrementMs ?: 0L).coerceAtLeast(0))
        }
        else -> legacy()
    }

    companion object {
        const val VERSION = 1

        fun clockModeOf(timeControl: TimeControl?): String = if (timeControl == null) "RISING" else "TIMED"
    }
}

/** Guarda só a última partida, em JSON, num [KeyValueStore]. */
class SessionRepository(private val store: KeyValueStore = InMemoryKeyValueStore()) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** [durable]: grava de forma síncrona (commit), para quando o processo pode morrer logo depois. */
    fun save(session: ActiveGameSession, durable: Boolean = false) {
        val raw = json.encodeToString(ActiveGameSession.serializer(), session)
        if (durable) store.putStringDurable(KEY, raw) else store.putString(KEY, raw)
    }

    /** null quando não há sessão, ou quando ela é ilegível, de outra versão ou tem lances inválidos. */
    fun load(): ActiveGameSession? {
        val raw = store.getString(KEY)?.takeIf { it.isNotBlank() } ?: return null
        val session = runCatching { json.decodeFromString(ActiveGameSession.serializer(), raw) }.getOrNull()
            ?: return null
        if (session.version != ActiveGameSession.VERSION) return null
        if (session.userColor !in setOf("WHITE", "BLACK")) return null
        if (replay(session) == null) return null
        // Tempo salvo invalido (negativo) vira "sem tempo" em vez de derrubar a retomada.
        return session.copy(
            clockWhiteMs = session.clockWhiteMs?.takeIf { it >= 0 },
            clockBlackMs = session.clockBlackMs?.takeIf { it >= 0 },
        )
    }

    fun clear() {
        store.putString(KEY, "")
    }

    companion object {
        const val KEY = "activeGame.v1"

        /** Reproduz os lances da sessão. null se algum lance for ilegal. */
        fun replay(session: ActiveGameSession): ChessGame? = replayMoves(session.movesUci, session.startFen)?.game
    }
}

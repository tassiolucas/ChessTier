package app.chesstier.sim

import kotlin.random.Random
import app.chesstier.TrainingFacade
import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.board.MockChessnutBoard
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameLoop
import app.chesstier.game.PlayerColor
import app.chesstier.renderApp
import app.chesstier.MatchStack
import app.chesstier.navigation.BackStack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicLong

/**
 * Simulador de partidas: roda um roteiro contra a [TrainingFacade] real e grava tudo o que o usuário veria.
 *
 * Saída em `composeApp/build/simulador/<nome>/`, mesmo quando o roteiro falha:
 * - `linha-do-tempo.md`: legível, um registro por linha, com o resultado no topo;
 * - `log.jsonl`: o mesmo, um JSON por linha, para ferramentas;
 * - `NN-<nome>.png`: prints da UI real nos momentos marcados com [Simulacao.print].
 *
 * Rodar: `./gradlew :composeApp:desktopTest --tests 'app.chesstier.sim.*'`
 *
 * [defeitoConhecido] (ex.: "#40") marca um cenário que hoje falha por um defeito já registrado: a falha vira
 * "⚠️ defeito conhecido" e não derruba a suíte; se o cenário passar, ele falha pedindo para tirar a marca.
 */
fun simular(
    nome: String,
    chessnut: SimulatedChessnutBoard? = null,
    sessaoSalva: ActiveGameSession? = null,
    oponente: List<String> = emptyList(),
    defeitoConhecido: String? = null,
    /** Motor de análise; null = o da plataforma (no desktop, o de material). */
    analista: AnalysisEngine? = null,
    /** Liga o momento de ensino (#7). Desligado por padrão: com ele, um erro grave segura o oponente até a escolha. */
    momentoDeEnsino: Boolean = false,
    /** Semente do sorteio do diretor e do redator: a mesma semente repete as mesmas falas. */
    semente: Int = 1,
    /** Motor de voz (#8); null = sem voz. */
    voz: app.chesstier.speech.SpeechEngine? = null,
    /** Progresso do jogador; passe o mesmo em dois cenários para simular fechar e abrir o app. */
    progresso: app.chesstier.data.ProgressRepository = InMemoryProgressRepository(),
    /** Coach do cenário. Os roteiros foram escritos para a exigência 0,5 da Sarah, o padrão do perfil novo. */
    coach: String = "sarah",
    /** Banco de quebra-cabeças do Treinar (#66); vazio por padrão. */
    bancoDePuzzles: app.chesstier.puzzle.PuzzleBank = app.chesstier.puzzle.PuzzleBank(emptyList()),
    /** Ritmo de legenda da fila de voz (AC-VOZ-14); o app liga [app.chesstier.speech.ReadPacing.READING]. */
    ritmo: app.chesstier.speech.ReadPacing = app.chesstier.speech.ReadPacing.OFF,
    /** Recebe o log `ChessTier/Voice` da fila (null = o log do sistema). */
    logVoz: ((String) -> Unit)? = null,
    /**
     * Tutores já apresentados nas Lições (AC-VOZ-16, #779): só um tutor apresentado fala com a pessoa (saudação, voz, balão da partida).
     * Vazio por padrão, como num perfil novo; o cenário que testa a fala de um tutor apresenta o tutor aqui.
     */
    apresentados: Set<String> = emptySet(),
    roteiro: suspend Simulacao.() -> Unit,
): Unit = runBlocking {
    val pasta = File("build/simulador/$nome").apply {
        deleteRecursively()
        mkdirs()
    }
    val sessions = SessionRepository(InMemoryKeyValueStore()).also { repo -> sessaoSalva?.let(repo::save) }
    val facade = TrainingFacade(
        random = Random(semente),
        board = chessnut ?: MockChessnutBoard(),
        engine = OponenteRoteirizado(oponente),
        progress = progresso,
        sessions = sessions,
        analyst = analista,
        puzzleBank = bancoDePuzzles,
        // O redator do app (bancos de frases dos recursos), como no Android e no desktop.
        writer = app.chesstier.ui.createDefaultCoachWriter(Random(semente + 1000)),
        speech = voz?.let { v -> logVoz?.let { l -> app.chesstier.speech.SpeechQueue(v, coverage = app.chesstier.speech.VoiceCoverage(l), log = l, pacing = ritmo) } ?: app.chesstier.speech.SpeechQueue(v, pacing = ritmo) } ?: app.chesstier.speech.SpeechQueue(),
    )
    apresentados.forEach { progresso.markIntroVideoSeen(it) } // antes do initialize: ele carrega os tutores apresentados
    // Carrega o perfil salvo antes: mudar o modo antes de abrir sobrescreveria o perfil com o padrão.
    facade.initialize()
    facade.setCoach(coach)
    if (!momentoDeEnsino) facade.setTeachMode(TeachMode.NEVER)
    val sim = Simulacao(nome, chessnut, facade, pasta)
    sim.observar()
    var erro: Throwable? = null
    try {
        sim.roteiro()
    } catch (falha: Throwable) {
        erro = falha
        sim.registrar("falhou", falha.message ?: falha.toString())
    } finally {
        delay(150) // deixa os últimos efeitos chegarem ao log
        sim.gravar(erro, defeitoConhecido)
        sim.encerrar()
        runCatching { facade.shutdown() }
    }
    when {
        defeitoConhecido == null -> if (erro != null) throw erro
        erro == null -> throw AssertionError("[$nome] passou: o defeito $defeitoConhecido parece resolvido, tire a marca")
    }
}

/** Um registro da linha do tempo: quando (ms desde o início), de que tipo e o quê. */
data class Registro(val ms: Long, val ordem: Long, val tipo: String, val texto: String)

class Simulacao internal constructor(
    val nome: String,
    private val chessnutSimulado: SimulatedChessnutBoard?,
    val facade: TrainingFacade,
    private val pasta: File,
) {
    private val inicio = System.nanoTime()
    private val ordem = AtomicLong()
    private val registros = ConcurrentLinkedQueue<Registro>()
    private val observadores = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var prints = 0

    /** O Chessnut simulado do cenário; falha clara quando o cenário é só de tela. */
    val chessnut: SimulatedChessnutBoard
        get() = requireNotNull(chessnutSimulado) { "o cenário '$nome' não tem Chessnut simulado" }

    // --- Leitura do que o usuário vê ---

    val lances: List<String> get() = facade.moves.value
    val leds: Set<String> get() = chessnutSimulado?.leds.orEmpty()
    val naTela: Boolean get() = facade.screenMode.value
    val partidaAtiva: Boolean get() = facade.gameActive.value
    /** Casas que a tela marca como erradas durante a arrumação. */
    val casasMarcadas: Set<String> get() = facade.arrangeMarks.value
    /** A posição que a tela desenha agora. */
    val posicaoNaTela: String? get() = facade.placement.value

    /** O primeiro registro da linha do tempo deste [tipo] (ex.: "tabuleiro"), na ordem em que apareceu. */
    fun primeiroRegistro(tipo: String): String? =
        registros.sortedWith(compareBy({ it.ms }, { it.ordem })).firstOrNull { it.tipo == tipo }?.texto
    /** Análise de cada lance da partida, na ordem (índice = lance - 1). */
    val analises: List<MoveAnalysis> get() = facade.analyses.value

    /** Falas decididas pelo diretor (#5), na ordem. */
    private val _falas = ConcurrentLinkedQueue<UtteranceSpec>()
    val falas: List<UtteranceSpec> get() = _falas.toList()

    /** Selos de conceito mostrados sobre o tabuleiro (#10), na ordem. */
    private val _selos = ConcurrentLinkedQueue<app.chesstier.badge.BadgeEvent>()
    val selos: List<app.chesstier.badge.BadgeEvent> get() = _selos.toList()

    /** Eventos de quebra-cabeça da partida (#65), na ordem. */
    private val _puzzles = ConcurrentLinkedQueue<app.chesstier.puzzle.PuzzleEvent>()
    val puzzleEventos: List<app.chesstier.puzzle.PuzzleEvent> get() = _puzzles.toList()

    /** Tipos de evento da partida, na ordem em que chegaram. */
    private val tiposDeEvento = ConcurrentLinkedQueue<String>()

    /** Quantas vezes chegou um evento deste tipo (ex.: "user_move", "placement_unrecognized"). */
    fun eventos(tipo: String): Int = tiposDeEvento.count { it == tipo }

    /** A posição das peças no Chessnut agora. */
    val posicaoNoChessnut: String? get() = chessnutSimulado?.lastPlacement?.value

    /** Alguma fala da coach contém [trecho]. */
    fun disse(trecho: String): Boolean = facade.coachFeed.value.any { trecho in it }

    // --- Passos do roteiro ---

    suspend fun abrirJogar() {
        passo("abre o app em Jogar")
        facade.initialize()
        facade.restoreLastSession()
    }

    suspend fun novaPartida(cor: PlayerColor) {
        passo("nova partida de ${if (cor == PlayerColor.WHITE) "brancas" else "pretas"}")
        facade.startGame(cor)
    }

    /**
     * Partida livre contra o tutor [tutorId] escolhido na bottom sheet de adversário (AC-JOG-13, #790 fase 2): o mesmo
     * `beginFreeMatch` que a tela de preparo chama, e então a partida começa. Sem tutor escolhido o Jogo livre é mudo (AC-JOG-12).
     * A força é a Maia 1500 dos demais cenários, não o Stockfish de Elo baixo da sheet: o Stockfish fraco do facade troca o lance do
     * oponente roteirizado por outro de propósito, e o roteiro deixaria de valer.
     */
    suspend fun novaPartidaLivreContra(tutorId: String, cor: PlayerColor) {
        passo("Jogo livre contra ${tutorId}, escolhido na sheet: ${if (cor == PlayerColor.WHITE) "brancas" else "pretas"}")
        facade.beginFreeMatch(
            app.chesstier.game.FreeMatchSetup(
                app.chesstier.engine.EngineKind.HUMAN_MAIA, 1500,
                if (cor == PlayerColor.WHITE) app.chesstier.game.FreeMatchColor.WHITE else app.chesstier.game.FreeMatchColor.BLACK,
                facade.boardPreference.selected, tutorId = tutorId,
            ),
        )
        facade.startGame(cor)
    }

    /** Lance tocando na tela (sem Chessnut ou com ele desconectado). */
    suspend fun tocar(uci: String) {
        passo("toca na tela: $uci")
        // Como a tela: o toque roda à parte. Ele pode ficar suspenso (o oponente esperando o momento de ensino),
        // então o roteiro segue depois de o lance ser processado ou de um tempo curto.
        val toque = observadores.launch { facade.simulateUci(uci) }
        withTimeoutOrNull(TOQUE_MS) { toque.join() }
    }

    /** Mexe nas peças do Chessnut e espera o tabuleiro assentar ("e2" to "" levanta, "e4" to "P" coloca). */
    suspend fun mover(descricao: String, vararg mudancas: Pair<String, String>) {
        passo("no Chessnut: $descricao")
        chessnut.edit(*mudancas)
        delay(ASSENTAR_MS)
    }

    /**
     * Mexe nas peças como uma mão faz, uma casa por vez, com [intervaloMs] entre cada toque
     * (abaixo do tempo de assentar = gesto contínuo; acima = a mão parou ali). Espera assentar no fim.
     */
    suspend fun gestos(descricao: String, vararg passos: Pair<String, String>, intervaloMs: Long = 120) {
        passo("no Chessnut: $descricao")
        passos.forEachIndexed { i, mudanca ->
            if (i > 0) delay(intervaloMs)
            chessnut.edit(mudanca)
        }
        delay(ASSENTAR_MS)
    }

    /** Espera parado, como quem pensa (deixa o tempo real correr). */
    suspend fun pausa(ms: Long) {
        registrar("nota", "pausa de $ms ms")
        delay(ms)
    }

    /** Coloca o Chessnut inteiro numa posição (arrumar tudo de uma vez). */
    suspend fun arrumar(descricao: String, posicao: String) {
        passo("no Chessnut: $descricao")
        chessnut.send(posicao)
        delay(ASSENTAR_MS)
    }

    fun conectar() {
        passo("liga o Chessnut")
        chessnut.plugIn()
    }

    fun desconectar() {
        passo("o Chessnut desconecta")
        chessnut.unplug()
    }

    suspend fun voltarLance() {
        passo("volta o lance")
        facade.takeBack()
    }

    /** Espera, em tempo real, até [condicao] valer; falha o cenário se não acontecer em [timeoutMs]. */
    suspend fun esperar(oQue: String, timeoutMs: Long = 6_000, condicao: Simulacao.() -> Boolean) {
        val t0 = System.nanoTime()
        val ok = withTimeoutOrNull(timeoutMs) {
            while (!condicao()) delay(20)
            true
        } ?: false
        val ms = (System.nanoTime() - t0) / 1_000_000
        if (!ok) throw AssertionError("[$nome] não aconteceu em $timeoutMs ms: $oQue")
        registrar("conferido", "$oQue ($ms ms)")
    }

    /** Confere agora, sem esperar. */
    fun conferir(oQue: String, condicao: Simulacao.() -> Boolean) {
        if (!condicao()) throw AssertionError("[$nome] não confere: $oQue")
        registrar("conferido", oQue)
    }

    /** Print da UI real neste momento. */
    fun print(nome: String, tela: BackStack = MatchStack) {
        prints++
        val arquivo = "%02d-%s.png".format(prints, nome)
        // O selo é transitório: o print o mostra só quando é do último lance do jogador (ou do lance logo antes da resposta).
        val selo = _selos.lastOrNull()?.takeIf { lances.size - it.ply in 0..1 }
        renderApp(facade, tela, File(pasta, arquivo), chessnut = chessnutSimulado, selo = selo)
        registrar("print", arquivo)
    }

    fun nota(texto: String) = registrar("nota", texto)

    // --- Gravação ---

    internal fun registrar(tipo: String, texto: String) {
        registros += Registro((System.nanoTime() - inicio) / 1_000_000, ordem.incrementAndGet(), tipo, texto)
    }

    private fun passo(texto: String) = registrar("passo", texto)

    /** Observa tudo o que a tela mostraria; cada coletor assina antes de o roteiro começar. */
    internal fun observar() {
        val f = facade
        observarEstado(f.prompt) { registrar("aviso", it) }
        observarEstado(f.moves) { registrar("lances", if (it.isEmpty()) "(nenhum)" else numerar(it)) }
        observarEstado(f.screenMode) { registrar("tabuleiro", if (it) "na tela" else "no Chessnut") }
        observarEstado(f.arrangeMarks) { if (it.isNotEmpty()) registrar("marcas", "casas marcadas na tela: ${it.sorted().joinToString(" ")}") }
        observarEstado(f.gameActive) { registrar("partida", if (it) "em andamento" else "parada") }
        observadores.launch(start = CoroutineStart.UNDISPATCHED) {
            var vistas = emptySet<String>()
            f.analyses.collect { lista ->
                lista.map { it.summary() }.filter { it !in vistas }.forEach { registrar("análise", it) }
                vistas = lista.mapTo(mutableSetOf()) { it.summary() }
            }
        }
        observadores.launch(start = CoroutineStart.UNDISPATCHED) {
            f.utterances.collect { u ->
                _falas += u
                val lance = u.insight?.let { "${app.chesstier.chess.MoveNotation.label(it.ply, it.san)} " }.orEmpty()
                registrar("diretor", "$lance${u.intent}${u.focus?.let { " · ${it.concept.id}" }.orEmpty()}${if (u.addressByName) " · pelo nome" else ""}")
            }
        }
        observadores.launch(start = CoroutineStart.UNDISPATCHED) {
            f.badges.collect { b ->
                _selos += b
                registrar("selo", "${app.chesstier.chess.MoveNotation.prefix(b.ply)}${b.conceptId} em ${b.square}${if (b.firstTime) " (primeira vez)" else ""}")
            }
        }
        observadores.launch(start = CoroutineStart.UNDISPATCHED) {
            f.puzzleEvents.collect { e ->
                _puzzles += e
                registrar("quebra-cabeça", e.toString())
            }
        }
        observarEstado(f.gameOver) { fim -> fim?.let { registrar("fim", listOfNotNull(it.result, it.reason).joinToString(" · ")) } }
        chessnutSimulado?.let { board ->
            observarEstado(board.connected) { registrar("conexão", if (it) "Chessnut conectado" else "Chessnut desconectado") }
            observarEstado(board.ledState) { registrar("leds", if (it.isEmpty()) "apagados" else it.sorted().joinToString(" ")) }
        }
        observadores.launch(start = CoroutineStart.UNDISPATCHED) {
            f.events.collect { e ->
                tiposDeEvento += e.kind
                val detalhe = e.detail.filterKeys { it in DETALHES }.entries.joinToString(" ") { "${it.key}=${it.value}" }
                registrar("evento", listOf(e.kind, detalhe).filter { it.isNotBlank() }.joinToString(" "))
            }
        }
        observadores.launch(start = CoroutineStart.UNDISPATCHED) {
            // O feed é mais novo primeiro e pode ganhar duas falas de uma vez: registra só as novas, em ordem.
            var vistas = emptyList<String>()
            f.coachFeed.collect { feed ->
                val novas = feed.takeWhile { it !in vistas }.reversed()
                novas.forEach { registrar("coach", it) }
                vistas = feed
            }
        }
    }

    private fun <T> observarEstado(fluxo: Flow<T>, aoMudar: (T) -> Unit) {
        observadores.launch(start = CoroutineStart.UNDISPATCHED) {
            fluxo.distinctUntilChanged().collect { aoMudar(it) }
        }
    }

    internal fun gravar(erro: Throwable?, defeitoConhecido: String? = null) {
        val linhas = registros.sortedWith(compareBy({ it.ms }, { it.ordem }))
        File(pasta, "log.jsonl").writeText(
            linhas.joinToString("\n", postfix = "\n") { r ->
                """{"ms":${r.ms},"tipo":${json(r.tipo)},"texto":${json(r.texto)}}"""
            },
        )
        val resultado = when {
            erro == null && defeitoConhecido == null -> "✅ passou"
            erro == null -> "❌ passou, mas está marcado com o defeito $defeitoConhecido: tire a marca"
            defeitoConhecido != null -> "⚠️ defeito conhecido $defeitoConhecido — ${erro.message}"
            else -> "❌ falhou — ${erro.message}"
        }
        val md = buildString {
            appendLine("# Cenário: $nome")
            appendLine()
            appendLine("**Resultado:** $resultado")
            appendLine()
            appendLine("**Estado final:** lances ${if (lances.isEmpty()) "(nenhum)" else numerar(lances)}; " +
                "tabuleiro ${if (naTela) "na tela" else "no Chessnut"}; partida ${if (partidaAtiva) "em andamento" else "parada"}" +
                (chessnutSimulado?.let { "; LEDs ${if (leds.isEmpty()) "apagados" else leds.sorted().joinToString(" ")}" } ?: ""))
            appendLine()
            appendLine("| tempo | tipo | o quê |")
            appendLine("|---:|---|---|")
            for (r in linhas) {
                val texto = if (r.tipo == "print") "[${r.texto}](${r.texto})" else r.texto.replace("|", "\\|").replace("\n", " ")
                appendLine("| %d,%03ds | %s | %s |".format(r.ms / 1000, r.ms % 1000, r.tipo, texto))
            }
        }
        File(pasta, "linha-do-tempo.md").writeText(md)
    }

    internal fun encerrar() = observadores.cancel()

    private companion object {
        /** O GameLoop só aceita a posição do Chessnut depois de ela ficar parada; um pouco de folga. */
        const val ASSENTAR_MS = GameLoop.DEFAULT_SETTLE_MS + 250
        /** Quanto o roteiro espera um toque na tela terminar antes de seguir (o toque continua à parte). */
        const val TOQUE_MS = 3_000L
        val DETALHES = setOf("san", "uci", "from", "to", "result", "reason", "message")

        fun numerar(lances: List<String>) = lances.chunked(2).mapIndexed { i, par -> "${i + 1}. ${par.joinToString(" ")}" }.joinToString(" ")

        fun json(texto: String) = buildString {
            append('"')
            for (c in texto) when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
            append('"')
        }
    }
}

/** Oponente que joga os lances do roteiro, na ordem; quando acabam, joga o primeiro lance legal. */
class OponenteRoteirizado(lances: List<String>) : ChessEngine {
    private val fila = ArrayDeque(lances)
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        fila.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

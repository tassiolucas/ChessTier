package app.chesstier.lab

import app.chesstier.GoldenGame
import app.chesstier.GoldenReplay
import app.chesstier.Section36
import app.chesstier.Spoken
import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.chess.ChessGame
import app.chesstier.coach.CoachPersona
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.stripTermMarks
import app.chesstier.match.PgnMoves
import app.chesstier.replayMoves
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import kotlin.random.Random

/**
 * Laboratório do comentarista (#585, spec #561 seção 9, I13): roda o diretor e o redator reais do tutor sobre uma partida
 * ou um PGN e mostra, lance a lance, o que cada tutor diria (momento, fala e motivo), para revisar volume e conteúdo
 * sem jogar no emulador. Como usar: `docs/coach/commentary-lab.md`.
 */
internal object CommentaryLab {
    /** Uma linha do relatório: um meio-lance, falado ou em silêncio. */
    data class Row(val ply: Int, val san: String, val byPlayer: Boolean, val spoken: Spoken?, val text: String?)

    /** O que um tutor disse numa partida inteira. */
    class Report(val persona: CoachPersona, val replay: GoldenReplay, val rows: List<Row>)

    /** Os lances (UCI) do PGN ou da lista de SAN. Lance ilegal falha com o número do lance e a posição. */
    fun uciMoves(pgn: String): List<String> {
        val game = ChessGame()
        return PgnMoves.sans(pgn).mapIndexed { i, san ->
            val move = game.parseMove(san)?.takeIf { game.applyMove(it) } ?: error("lance ${i + 1} ($san) ilegal em ${game.fen()}")
            move.uci()
        }
    }

    fun sanOf(moves: List<String>): List<String> {
        val game = ChessGame()
        return moves.map { uci ->
            val move = game.legalMoves().first { it.uci() == uci }
            game.san(move).also { game.applyMove(move) }
        }
    }

    /** O redator do app para [persona] (catálogo de frases da Sarah, banco de frases dos demais), lido de [coachDir]. */
    fun writerFor(coachDir: File, seed: Int = 1) = BankLoadingWriter(
        Random(seed),
        warn = { System.err.println(it) },
        loadCatalog = { id -> if (id in CATALOG_COACHES) EventCatalog.parse(file(coachDir, id).readText()) else null },
        loadBank = { id -> PhraseBank.parse(file(coachDir, id).readText()) },
    )

    /** Como o app (`CATALOG_COACHES`): só a Sarah fala pelo catálogo. */
    val CATALOG_COACHES = setOf("sarah")

    private fun file(coachDir: File, id: String) = File(coachDir, "$id/pt-BR.json")

    /** Dá a fala (texto do balão, sem as marcas de termo) a cada fala do diretor, na ordem, lembrando as últimas como o app. */
    suspend fun report(game: GoldenGame, engine: AnalysisEngine, persona: CoachPersona, coachDir: File): Report {
        val spoken = replayMoves(game, engine, persona)
        val writer = writerFor(coachDir)
        val recent = ArrayDeque<String>()
        val byPly = spoken.associateBy { it.ply }
        val sans = sanOf(game.moves)
        val rows = sans.mapIndexed { i, san ->
            val ply = i + 1
            val s = byPly[ply]
            val text = s?.let { writer.write(it.spec, WriterContext("", persona, recent.toList())) }?.let(::stripTermMarks)
            if (text != null) { recent.addFirst(text); if (recent.size > 10) recent.removeLast() }
            Row(ply, san, byPlayer = (ply % 2 == 1) == game.playerWhite, spoken = s, text = text)
        }
        return Report(persona, GoldenReplay(game, spoken), rows)
    }

    /** O motivo da fala: o que o diretor viu (conceito, detalhe, razão) em uma linha curta. */
    fun reason(spec: UtteranceSpec): String =
        listOfNotNull(spec.focus?.concept?.name, spec.detail, spec.why?.let { it::class.simpleName }).joinToString(" · ").ifEmpty { "-" }

    private fun number(ply: Int) = "${(ply + 1) / 2}${if (ply % 2 == 1) "." else "..."}"

    /** O relatório de um tutor: uma linha por meio-lance (silêncio aparece como `·`), e as metas da seção 3.6 no fim. */
    fun format(r: Report): String = buildString {
        appendLine("## ${r.persona.name} · partida ${r.replay.game.id} · jogador de ${if (r.replay.game.playerWhite) "brancas" else "pretas"}")
        appendLine("lance | quem | evento | intenção | motivo | fala")
        for (row in r.rows) {
            val who = if (row.byPlayer) "eu" else "ele"
            val s = row.spoken
            if (s == null) appendLine("${number(row.ply)}${row.san} | $who | · |")
            else appendLine("${number(row.ply)}${row.san} | $who | ${s.spec.event ?: "-"} | ${s.spec.intent} | ${reason(s.spec)} | ${row.text ?: "(sem texto)"}")
        }
        append(summary(r))
    }

    fun summary(r: Report): String {
        val m = Section36(listOf(r.replay))
        val silent = r.rows.count { it.spoken != null && it.text == null }
        return buildString {
            appendLine("-- metas da seção 3.6 (${r.persona.name})")
            append(m.summary())
            appendLine("falas do diretor sem texto no redator: $silent")
        }
    }
}

/** Stockfish por UCI em processo próprio, para analisar PGN que não está gravado (devbox; não roda no CI). Config do Anexo C: 3 linhas, 350 ms. */
internal class UciAnalysisEngine(private val path: String, private val movetimeMs: Long = 350) : AnalysisEngine {
    override val name = "stockfish ($path)"
    private val process = ProcessBuilder(path).redirectErrorStream(true).start()
    private val input = BufferedReader(InputStreamReader(process.inputStream))
    private val output = process.outputStream.bufferedWriter()
    private var multiPv = 0
    private val cache = mutableMapOf<String, PositionAnalysis>()

    init { send("uci"); waitFor("uciok") }

    private fun send(s: String) { output.write(s + "\n"); output.flush() }
    private fun waitFor(token: String) { while (true) { val l = input.readLine() ?: error("o motor encerrou"); if (l.startsWith(token)) return } }

    override suspend fun stop() { runCatching { send("quit") }; process.destroy() }

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis = cache.getOrPut("$fen#$multiPv") {
        if (this.multiPv != multiPv) { send("setoption name MultiPV value $multiPv"); this.multiPv = multiPv }
        send("isready"); waitFor("readyok")
        send("position fen $fen"); send("go movetime ${this.movetimeMs}")
        val white = fen.split(' ')[1] == "w"
        val best = sortedMapOf<Int, Line>()
        var depth = 0
        while (true) {
            val l = input.readLine() ?: error("o motor encerrou")
            if (l.startsWith("bestmove")) break
            parseInfo(l, white)?.let { (k, line, d) -> best[k] = line; depth = d }
        }
        PositionAnalysis(fen, best.values.toList(), depth)
    }

    companion object {
        private val INFO = Regex("""depth (\d+) .*multipv (\d+) score (cp|mate) (-?\d+).* pv (.*)""")

        /** Uma linha `info` do motor em (multipv, linha, profundidade); a avaliação vira o ponto de vista das brancas. */
        fun parseInfo(line: String, whiteToMove: Boolean): Triple<Int, Line, Int>? {
            val m = INFO.find(line) ?: return null
            val (depth, k, kind, raw, pv) = m.destructured
            val v = raw.toInt() * if (whiteToMove) 1 else -1
            val eval = if (kind == "cp") Eval(cp = v) else Eval(mate = v)
            return Triple(k.toInt(), Line(eval, pv.trim().split(' ').take(6)), depth.toInt())
        }
    }
}

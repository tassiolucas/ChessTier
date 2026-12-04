package app.chesstier.review

import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.writer.Pecas
import app.chesstier.insight.Motif
import app.chesstier.insight.MotifClassifier
import app.chesstier.insight.MotifHit
import app.chesstier.insight.PieceType

/** O detalhe silencioso de um lance-chave (spec #561, seção 5): fica no card, nunca é falado, e pode ter casa e lance. */
data class ReviewDetail(
    /** Âmbar no lance jogado, verde no melhor lance (só quando ele é outro). */
    val arrows: List<BoardArrow>,
    /** A linha do motor do melhor lance, até [ReviewExplainer.ENGINE_LINE_PLIES] lances em SAN. */
    val engineLine: List<String>,
    /** O que o tutor joga depois do lance do jogador, até [ReviewExplainer.PUNISH_LINE_PLIES] lances em SAN. */
    val punishLine: List<String>,
    val winBefore: Double,
    val winAfter: Double,
    /** A chance perdida (AC-REV-11): o que o adversário deixou e o lance que ganhava; null se o jogador aproveitou ou não houve erro. */
    val missedChance: MissedChanceNote? = null,
    /** A chance aproveitada (#831): o que o adversário deixou e o lance do jogador que o puniu; null se não houve. */
    val seizedChance: MissedChanceNote? = null,
)

/** "Aqui [o bispo] dele ficou solto; dava para ganhar com [Bxd5]". [piece] é a peça solta com artigo ("o bispo", "a dama"), se foi isso. */
data class MissedChanceNote(val piece: String?, val bestSan: String?, val gain: ChanceGain = ChanceGain.NONE)

/** O que o lance certo ganhava (#831): o mate, material numa captura, ou nada que a análise distinga. */
enum class ChanceGain { MATE, MATERIAL, NONE }

/** As falas do lance-chave, na ordem (cena, porquê quando há, lição), e o [detail] silencioso. */
data class ReviewExplanation(val specs: List<UtteranceSpec>, val detail: ReviewDetail)

/**
 * Revisão explicada (#578, spec #561 seção 5). Cada lance-chave vira cena + porquê + lição, escolhidas por id no catálogo
 * (`REV.cena.*`, `REV.porque.*`, `REV.licao.N`), e um detalhe silencioso. O porquê vem do [MotifClassifier] sobre a PV
 * do motor e só vale se o motivo aparece nos 2 primeiros lances dela (D7); sem motivo, o jogador ouve a fala geral e o tutor, nada.
 */
object ReviewExplainer {
    const val ENGINE_LINE_PLIES = 5
    const val PUNISH_LINE_PLIES = 3

    /** Motivo → (chave `REV.porque.*`, número da `REV.licao.N`). */
    private val byMotif = mapOf(
        Motif.FORK to ("garfo" to 11), Motif.PIN to ("cravada" to 11), Motif.SKEWER to ("espeto" to 11),
        Motif.DISCOVERED to ("descoberto" to 11), Motif.HANGING to ("captura" to 1), Motif.MATE_THREAT to ("mate" to 2),
    )
    private const val LOOSE_PIECE = "hangs_piece"
    private const val LOOSE_LESSON = 1

    /** Lição quando não há motivo, pela cena. */
    private val lessonByScene = mapOf(
        "player_gain" to 8, "player_missed" to 2, "player_costly" to 4, "player_worse" to 4, "opp_slip" to 1, "opp_strong" to 8,
    )

    private val sceneKey = mapOf(
        "player_gain" to "ganho", "player_missed" to "perdido", "player_costly" to "custou",
        "player_worse" to "pior", "opp_slip" to "deslize", "opp_strong" to "forte",
    )

    fun explain(m: KeyMoment): ReviewExplanation {
        val scene = KeyMomentPicker.specFor(m)
        val sceneDetail = scene.detail.orEmpty()
        val (why, lesson) = whyAndLesson(m, sceneDetail)
        val specs = listOfNotNull(
            scene,
            why?.let { UtteranceSpec(Intent.REVIEW_WHY, detail = it) },
            UtteranceSpec(Intent.REVIEW_LESSON, detail = lesson.toString()),
        )
        return ReviewExplanation(specs, detailOf(m))
    }

    private fun whyAndLesson(m: KeyMoment, scene: String): Pair<String?, Int> {
        val hit = confirmedMotif(m)
        if (hit != null) {
            if (hit.motif == Motif.MATE_IN_N) return "mate${hit.mateIn}" to 2
            byMotif[hit.motif]?.let { return it.first to it.second }
        }
        // Sem motivo na PV: a peça solta do lance jogado, depois a fala geral (só para o jogador). O lance do tutor fica sem porquê.
        if (m.byPlayer && LOOSE_PIECE in m.conceptIds && m.delta < 0) return "solta" to LOOSE_LESSON
        val general = if (m.byPlayer && m.delta < 0 && m.bestUci != null) "geral" else null
        return general to lessonByScene.getValue(scene)
    }

    /** O motivo do melhor lance, confirmado nos 2 primeiros lances da PV. Do escorregão do tutor não sai porquê (o melhor lance era dele). */
    internal fun confirmedMotif(m: KeyMoment): MotifHit? {
        if (!m.byPlayer && m.delta > 0) return null
        val pv = m.bestPv.ifEmpty { return null }
        val whiteToMove = runCatching { ChessGame.fromFen(m.fenBefore).sideToMove }.getOrNull()?.let { it.toString().startsWith("W", true) } ?: true
        val mate = m.bestMate?.let { if (whiteToMove) it else -it }
        return MotifClassifier.confirm(m.fenBefore, Line(Eval(mate = mate), pv))
    }

    private fun detailOf(m: KeyMoment): ReviewDetail {
        val arrows = buildList {
            add(BoardArrow(m.uci.substring(0, 2), m.uci.substring(2, 4), ArrowStyle.PLAYED))
            m.bestUci?.takeIf { it.take(4) != m.uci.take(4) }?.let { add(BoardArrow(it.substring(0, 2), it.substring(2, 4), ArrowStyle.BEST)) }
        }
        val after = runCatching { ChessGame.fromFen(m.fenBefore).also { g -> g.applyMove(Move.fromUci(m.uci)!!) }.fen() }.getOrNull()
        return ReviewDetail(
            arrows = arrows,
            engineLine = sanLine(m.fenBefore, m.bestPv, ENGINE_LINE_PLIES),
            punishLine = if (after != null && m.byPlayer) sanLine(after, m.punishPv, PUNISH_LINE_PLIES) else emptyList(),
            winBefore = m.playerWinBefore,
            winAfter = m.playerWinAfter,
            missedChance = m.missedChance?.takeIf { m.byPlayer }?.let { noteOf(it, m.bestSan, m.bestMate != null) },
            seizedChance = m.seizedChance?.takeIf { m.byPlayer }?.let { noteOf(it, m.san, m.san.endsWith("#")) },
        )
    }

    /** O que o adversário deixou ([chance]) e o lance [san] que ganhava ou ganhou: mate, depois peça solta, depois captura. */
    private fun noteOf(chance: MissedChance, san: String?, mate: Boolean): MissedChanceNote {
        val piece = PieceType.entries.firstOrNull { it.name == chance.loosePiece }
        val gain = when {
            mate -> ChanceGain.MATE
            san?.contains('x') == true -> ChanceGain.MATERIAL
            else -> ChanceGain.NONE
        }
        return MissedChanceNote(piece?.let(Pecas::artigo), san, gain)
    }

    /** A linha em SAN, parando no limite ou no primeiro lance ilegal. */
    internal fun sanLine(fen: String, pv: List<String>, limit: Int): List<String> {
        val game = runCatching { ChessGame.fromFen(fen) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<String>()
        for (uci in pv.take(limit)) {
            val move = Move.fromUci(uci)?.takeIf { game.isLegal(it) } ?: break
            out += game.san(move)
            game.applyMove(move)
        }
        return out
    }

    /** Toda chave ou id que o explicador pode pedir ao catálogo (o teste confere que a Sarah tem cada uma). */
    fun catalogIds(): Set<String> = buildSet {
        sceneKey.values.forEach { add("REV.cena.$it") }
        byMotif.values.forEach { add("REV.porque.${it.first}"); add("REV.licao.${it.second}") }
        listOf("mate1", "mate2", "mate3", "solta", "geral").forEach { add("REV.porque.$it") }
        add("REV.licao.2"); add("REV.licao.$LOOSE_LESSON")
        lessonByScene.values.forEach { add("REV.licao.$it") }
    }

    /** `REV.cena.<chave>` da cena (`player_gain`...). */
    internal fun sceneKeyOf(detail: String?): String? = sceneKey[detail]
}

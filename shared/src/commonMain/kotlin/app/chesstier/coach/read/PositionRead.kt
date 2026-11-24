package app.chesstier.coach.read

import app.chesstier.analysis.Line
import app.chesstier.analysis.Side
import app.chesstier.analysis.winPercent
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.threat.Threat
import app.chesstier.insight.MotifClassifier
import app.chesstier.insight.MotifHit

enum class MaterialClass {
    EQUAL, SMALL, CLEAR, DECISIVE;

    companion object {
        /** Saldo em peões (qualquer sinal): < 1 igual, 1–2 pequena, 3–4 clara, ≥ 5 decisiva. */
        fun of(pawns: Int): MaterialClass = when (kotlin.math.abs(pawns)) {
            0 -> EQUAL
            1, 2 -> SMALL
            3, 4 -> CLEAR
            else -> DECISIVE
        }
    }
}

enum class WinState {
    LOST, WORSE, BALANCED, BETTER, WINNING;

    companion object {
        /** ≤ 10 perdida · ≤ 30 pior · 30–70 equilibrada · ≥ 70 melhor · ≥ 90 ganha na prática. */
        fun of(winPct: Double): WinState = when {
            winPct <= 10 -> LOST
            winPct <= 30 -> WORSE
            winPct >= 90 -> WINNING
            winPct >= 70 -> BETTER
            else -> BALANCED
        }
    }
}

/** A lance jogado: a posição antes e o lance, para achar o motivo dele. */
data class PlayedMove(val fenBefore: String, val uci: String)

/**
 * Leitura da posição por lance (spec #561, seção 2). Tudo do ponto de vista do jogador: [winPct], [swing] e
 * [materialPawns] são positivos quando ele está melhor.
 */
data class PositionRead(
    val phase: CoachPhase,
    val materialPawns: Int,
    val materialClass: MaterialClass,
    val winPct: Double,
    val swing: Double,
    val state: WinState,
    val flips: Int,
    val threat: Threat?,
    /** Motivo do lance jogado (sem confirmação na PV: ele já foi jogado). */
    val motif: MotifHit?,
    /** Tática à mão: só na vez do jogador, com melhor lance claro ou mate curto, confirmada na PV. */
    val availableMotif: MotifHit?,
    /** Mate do jogador na melhor linha (qualquer N). */
    val mateIn: Int?,
    /** Peças maiores e menores no tabuleiro (as duas cores), para o evento de troca. */
    val pieces: Int = 0,
) {
    companion object {
        const val OPENING_UNTIL_PLY = 16
        const val FLIP_WINDOW = 10
        const val AVAILABLE_GAP = 20.0
        private const val BETTER_FROM = 55.0
        private const val WORSE_UNTIL = 45.0

        /**
         * [fen] é a posição lida, [ply] o meio-lance já jogado, [history] as chances do jogador nos últimos
         * lances, [lines] a análise de [fen] (melhor linha primeiro).
         */
        fun of(
            fen: String,
            ply: Int,
            player: Side,
            winPctBefore: Double,
            winPctAfter: Double,
            history: List<Double> = emptyList(),
            lines: List<Line> = emptyList(),
            threat: Threat? = null,
            played: PlayedMove? = null,
        ): PositionRead {
            val placement = fen.trim().substringBefore(' ')
            val pawns = materialFor(placement, player)
            val best = lines.firstOrNull()
            val toMove = Side.ofSideToMove(fen.trim().split(' ').getOrNull(1)?.firstOrNull() ?: 'w')
            return PositionRead(
                phase = phaseOf(placement, ply),
                materialPawns = pawns,
                materialClass = MaterialClass.of(pawns),
                winPct = winPctAfter,
                swing = winPctAfter - winPctBefore,
                state = WinState.of(winPctAfter),
                flips = flips(history),
                threat = threat,
                motif = played?.let { MotifClassifier.classify(it.fenBefore, it.uci) },
                availableMotif = if (toMove == player) available(fen, toMove, lines) else null,
                mateIn = best?.eval?.forSide(player)?.mate?.takeIf { it > 0 },
                pieces = placement.count { it.lowercaseChar() in "nbrq" },
            )
        }

        /** Abertura até o meio-lance 16; final com ≤ 6 peças maiores/menores, ou sem damas e ≤ 8; meio-jogo no resto. */
        fun phaseOf(placement: String, ply: Int): CoachPhase {
            if (ply < OPENING_UNTIL_PLY) return CoachPhase.OPENING
            val pieces = placement.filter { it.lowercaseChar() in "nbrq" }
            val queens = pieces.count { it.lowercaseChar() == 'q' }
            return if (pieces.length <= 6 || (queens == 0 && pieces.length <= 8)) CoachPhase.ENDGAME else CoachPhase.MIDDLEGAME
        }

        private fun materialFor(placement: String, player: Side): Int {
            val values = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9)
            val white = placement.sumOf { c -> (values[c.lowercaseChar()] ?: 0) * if (c.isUpperCase()) 1 else -1 }
            return white * player.sign
        }

        /** Quantas vezes o lado melhor mudou nos últimos [FLIP_WINDOW] valores (corte 45/55; no meio nada muda). */
        fun flips(history: List<Double>): Int {
            var side = 0
            var count = 0
            for (p in history.takeLast(FLIP_WINDOW)) {
                val now = when {
                    p >= BETTER_FROM -> 1
                    p <= WORSE_UNTIL -> -1
                    else -> 0
                }
                if (now == 0) continue
                if (side != 0 && now != side) count++
                side = now
            }
            return count
        }

        private fun available(fen: String, mover: Side, lines: List<Line>): MotifHit? {
            val best = lines.firstOrNull() ?: return null
            val shortMate = best.eval.forSide(mover).mate?.let { it in 1..MotifClassifier.MAX_MATE } == true
            val second = lines.getOrNull(1)
            val clear = second != null && pct(best, mover) - pct(second, mover) >= AVAILABLE_GAP
            if (!shortMate && !clear) return null
            return MotifClassifier.confirm(fen, best)?.takeIf { it.byMover }
        }

        private fun pct(line: Line, side: Side) = winPercent(line.eval.forSide(side).asCp())
    }
}

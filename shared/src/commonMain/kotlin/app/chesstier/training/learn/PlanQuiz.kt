package app.chesstier.training.learn

import app.chesstier.chess.ChessGame
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlin.random.Random

/** Pergunta de 3 opções "qual o plano aqui?" (AC-ACA-22): [correct] é o índice da certa em [options]. */
data class PlanQuiz(val options: List<String>, val correct: Int) {
    companion object {
        const val OPTIONS = 3
        fun of(correct: String, pool: List<String>, seed: Int): PlanQuiz? {
            val right = correct.trim()
            val seen = hashSetOf(key(right))
            val wrong = pool.map { it.trim() }.filter { it.isNotEmpty() && seen.add(key(it)) }
            if (wrong.size < OPTIONS - 1) return null
            val rng = Random(seed)
            val picked = wrong.shuffled(rng).take(OPTIONS - 1).toMutableList()
            val at = rng.nextInt(OPTIONS)
            picked.add(at, right)
            return PlanQuiz(picked, at)
        }

        private fun key(s: String) = s.trim().lowercase()
        /** O texto do lance como opção: o `plan`, ou os `tags` quando não há plano; nulo se não há nenhum dos dois. */
        fun label(plan: String?, tags: List<String>): String? =
            plan?.trim()?.takeIf { it.isNotEmpty() }
                ?: tags.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ").takeIf { it.isNotEmpty() }
                    ?.replaceFirstChar { it.uppercase() }
        /** Planos candidatos a errados: os dos lances do aluno de [pack], começando pelos de outras linhas que [lineId]. */
        fun poolOf(pack: TrainingPack, lineId: String): List<String> {
            val student = if (pack.side == PackSide.WHITE) 'w' else 'b'
            fun labels(line: PackLine): List<String> {
                val game = ChessGame.fromFen(line.startFen ?: ChessGame.STARTING_FEN)
                return line.moves.mapNotNull { m ->
                    val mine = game.sideToMove == student
                    val move = game.parseMove(m.san)
                    if (move != null) game.applyMove(move)
                    if (mine && move != null) label(m.plan, m.tags) else null
                }
            }
            val (own, others) = pack.lines.partition { it.id == lineId }
            return (others + own).flatMap { labels(it) }.distinct()
        }
    }
}

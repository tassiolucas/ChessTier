package app.chesstier.mistakes

import app.chesstier.analysis.Line
import app.chesstier.insight.Motif
import app.chesstier.insight.MotifClassifier
import app.chesstier.insight.MotifHit
import app.chesstier.puzzle.Puzzle

/**
 * The tactical theme of a mistake (#694, AC-TRE-16): Garfo, Cravada, Mate em 1... instead of a lesson title.
 * Puzzles bring their own Lichess tags; a game mistake takes the motive [MotifClassifier] finds in the move the player missed.
 */
object TacticalThemes {
    /** Lichess tag -> pt-BR name, most specific first: the first tag of this list a puzzle carries names it. */
    private val lichess: List<Pair<String, String>> = listOf(
        "mateIn1" to "Mate em 1", "mateIn2" to "Mate em 2", "mateIn3" to "Mate em 3", "mateIn4" to "Mate em 4", "mateIn5" to "Mate em 5",
        "backRankMate" to "Mate do corredor", "smotheredMate" to "Mate sufocado", "anastasiaMate" to "Mate de Anastácia",
        "arabianMate" to "Mate árabe", "bodenMate" to "Mate de Boden", "doubleBishopMate" to "Mate dos dois bispos",
        "dovetailMate" to "Mate de cauda de andorinha", "hookMate" to "Mate de gancho", "killBoxMate" to "Mate da caixa",
        "vukovicMate" to "Mate de Vuković",
        "fork" to "Garfo", "pin" to "Cravada", "skewer" to "Espeto", "hangingPiece" to "Peça solta",
        "discoveredAttack" to "Ataque descoberto", "doubleCheck" to "Xeque duplo", "trappedPiece" to "Peça presa",
        "xRayAttack" to "Raio X", "attraction" to "Atração", "deflection" to "Desvio", "clearance" to "Desobstrução",
        "interference" to "Interferência", "capturingDefender" to "Captura do defensor", "sacrifice" to "Sacrifício",
        "exposedKing" to "Rei exposto", "intermezzo" to "Lance intermediário", "zugzwang" to "Zugzwang",
        "quietMove" to "Lance tranquilo", "attackingF2F7" to "Ataque a f2/f7", "promotion" to "Promoção",
        "underPromotion" to "Subpromoção", "advancedPawn" to "Peão avançado", "kingsideAttack" to "Ataque no lado do rei",
        "queensideAttack" to "Ataque no lado da dama", "defensiveMove" to "Lance defensivo",
        "mate" to "Xeque-mate",
        "pawnEndgame" to "Final de peões", "rookEndgame" to "Final de torres", "bishopEndgame" to "Final de bispos",
        "knightEndgame" to "Final de cavalos", "queenEndgame" to "Final de damas", "queenRookEndgame" to "Final de dama e torre",
    )

    /** The name of the most specific Lichess tag in [tags]; null when none is a tactic we name (phase and length tags say nothing). */
    fun fromLichess(tags: Collection<String>): String? = lichess.firstOrNull { it.first in tags }?.second

    /** A puzzle's theme: its own tags first, then the coach concept it was filed under; null when it has neither. */
    fun ofPuzzle(puzzle: Puzzle): String? = fromLichess(puzzle.themes) ?: puzzle.concepts.firstOrNull()?.displayName

    /** The name of a motive found by the move classifier. */
    fun ofMotif(hit: MotifHit): String = when (hit.motif) {
        Motif.FORK -> "Garfo"
        Motif.PIN -> "Cravada"
        Motif.SKEWER -> "Espeto"
        Motif.DISCOVERED -> "Ataque descoberto"
        Motif.HANGING -> "Peça solta"
        Motif.MATE_THREAT -> "Ameaça de mate"
        Motif.MATE_IN_N -> "Mate em ${hit.mateIn ?: 1}"
    }

    /**
     * What the player missed in [fen]: the motive of [bestUci], confirmed on the engine's best line when there is one
     * (it also says "Mate em 2"), else the plain classifier. Null when the position says nothing tactical.
     */
    fun ofMissedMove(fen: String, bestUci: String, bestLine: Line? = null): String? {
        val hit = bestLine?.takeIf { it.pvUci.firstOrNull() == bestUci }?.let { MotifClassifier.confirm(fen, it) }?.takeIf { it.byMover }
            ?: MotifClassifier.classify(fen, bestUci)
        return hit?.let(::ofMotif)
    }

    /** Name used when the position says nothing tactical and nothing else names it. */
    const val GENERIC = "Tática"

    /**
     * The theme of a puzzle mistake, never a lesson title: the puzzle's Lichess tags, else the motive [MotifClassifier] finds on the
     * missed move, else the coach concept of the puzzle or of its lesson stop ([stopConcept]), else [GENERIC].
     */
    fun ofMistake(puzzle: Puzzle, fen: String, bestUci: String, stopConcept: String? = null): String =
        fromLichess(puzzle.themes) ?: ofMissedMove(fen, bestUci) ?: puzzle.concepts.firstOrNull()?.displayName ?: stopConcept ?: GENERIC
}

package app.chesstier.training.pack

import app.chesstier.academy.openings.Ficha
import app.chesstier.academy.openings.FichaLine
import app.chesstier.academy.openings.FichaSide

/**
 * Bridge to the Academy: an opening pack from the standard start becomes a [Ficha], so [app.chesstier.academy.openings.LineTrainer]
 * keeps working on it. Null for other phases, custom start positions or a missing ECO. The first line is the main line.
 */
fun TrainingPack.toFicha(): Ficha? {
    val code = eco ?: return null
    if (phase != PackPhase.OPENING || lines.isEmpty() || lines.any { it.startFen != null }) return null
    val plan = intro.plan ?: intro.why
    fun pgn(l: PackLine) = l.moves.joinToString(" ") { it.san }
    return Ficha(
        id = id, eco = code, name = title,
        side = if (side == PackSide.WHITE) FichaSide.WHITE else FichaSide.BLACK,
        levelMin = level(eloMin), levelMax = level(eloMax),
        pgn = pgn(lines.first()), why = intro.why, whitePlans = listOf(plan), blackPlans = listOf(plan), structure = intro.why,
        variations = lines.drop(1).map { FichaLine(it.name, pgn(it), it.moves.firstNotNullOfOrNull { m -> m.why } ?: intro.why) },
        noTrapsNote = "Pacote de treino: sem armadilhas catalogadas.",
    )
}

private fun level(elo: Int) = when { elo < 1000 -> 1; elo < 1400 -> 2; elo < 1800 -> 3; else -> 4 }

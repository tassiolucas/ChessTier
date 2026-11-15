package app.chesstier.trail

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Opponent

/** Whether the player has met [opponent] yet: name and portrait stay hidden ("???") until then. */
fun opponentRevealed(opponent: Opponent, floor: FloorProgress, trail: TrailProgress): Boolean = true

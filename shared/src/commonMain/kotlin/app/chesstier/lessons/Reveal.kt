package app.chesstier.lessons

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Opponent

/**
 * Whether the player has met [opponent] yet: name and portrait stay hidden ("???") until then.
 * Floor one is met when its trail is finished; floors without a trail yet are met once open.
 */
fun opponentRevealed(opponent: Opponent, floor: FloorProgress, trail: LessonProgress): Boolean = when {
    floor == FloorProgress.Won -> true
    floor == FloorProgress.Locked -> false
    opponent.floor == 1 -> trail.bossUnlocked(TutorLessons.SARAH)
    else -> true
}

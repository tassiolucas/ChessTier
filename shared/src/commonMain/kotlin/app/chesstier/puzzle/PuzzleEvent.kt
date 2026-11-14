package app.chesstier.puzzle

import app.chesstier.insight.Concept

/** What the player's game did to the puzzle collection (#65); the UI and the coach read these from the facade. */
sealed interface PuzzleEvent {
    /** The player found a tactic in the game. [firstTime] is true only for the first find of [concept]: that is the seal. */
    data class Found(val concept: Concept, val firstTime: Boolean) : PuzzleEvent

    /** The player missed a tactic; it was saved to train. */
    data class Missed(val concept: Concept) : PuzzleEvent

    /** The theme of [concept] was unlocked by playing it: [bankCount] puzzles of the bank are now available. */
    data class ThemeUnlocked(val concept: Concept, val bankCount: Int) : PuzzleEvent
}

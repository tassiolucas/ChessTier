package app.chesstier.puzzle

import app.chesstier.platform.logInfo

/** Draws the positions of a lesson's puzzle stop from the floor pack: its theme, the floor band, easiest first, no repeat in the session. */
class LessonStopPicker(private val log: (String) -> Unit = ::logInfo) {
    /** Next position for [stopKey] or null when the pack has none at all. */
    fun next(stopKey: String, pack: LessonPack, themes: Set<String>, count: Int): LessonPosition? = null
}

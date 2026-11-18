package app.chesstier.training.session

import app.chesstier.training.pack.PackPhase

/** The three tracks of the training content; each one is a folder in R2 (`v1/training/<folder>/<id>.json`). */
enum class TrainingTrack(val folder: String) {
    OPENINGS("openings"), MIDDLEGAME("middlegame"), ENDGAMES("endgames");

    fun path(id: String) = "v1/training/$folder/$id.json"

    companion object {
        fun of(phase: PackPhase) = when (phase) {
            PackPhase.OPENING -> OPENINGS
            PackPhase.MIDDLEGAME -> MIDDLEGAME
            PackPhase.ENDGAME -> ENDGAMES
        }
    }
}

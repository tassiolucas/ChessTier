package app.chesstier.ui.match

import app.chesstier.match.MatchPose
import app.chesstier.resources.Res
import app.chesstier.resources.sarah_bust
import app.chesstier.resources.sarah_idle
import app.chesstier.resources.sarah_thinking
import org.jetbrains.compose.resources.DrawableResource

/** Portrait art per opponent; null means no art yet and the screen keeps the dashed placeholder. */
fun matchPortrait(opponentName: String, pose: MatchPose): DrawableResource? = when (opponentName) {
    "Sarah" -> when (pose) {
        MatchPose.Idle -> Res.drawable.sarah_idle
        MatchPose.Thinking -> Res.drawable.sarah_thinking
    }
    else -> null
}

/** Bust (shoulders up) portrait for the lesson match header; null = placeholder box. */
fun lessonBust(tutorName: String): DrawableResource? = when (tutorName) {
    "Sarah" -> Res.drawable.sarah_bust
    else -> null
}

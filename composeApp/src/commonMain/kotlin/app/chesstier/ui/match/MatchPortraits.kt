package app.chesstier.ui.match

import app.chesstier.coach.reaction.Expression
import app.chesstier.match.MatchPose
import app.chesstier.ui.TutorArt
import org.jetbrains.compose.resources.DrawableResource

/**
 * Portrait art per opponent, looked up by file name (see [TutorArtCatalog]); null means no art yet and the screen shows [app.chesstier.ui.TutorPlaceholder].
 * [expression] (#622) is the face the reaction engine asks for; without it the pose decides (waiting = neutral, calculating = thinking).
 * A tutor without art for an expression falls back to its neutral one.
 */
fun matchPortrait(opponentName: String, pose: MatchPose, expression: Expression? = null): DrawableResource? = TutorArt.face(opponentName, pose, expression)

/** Bust (shoulders up) portrait for the lesson match header; null = placeholder. */
fun lessonBust(tutorName: String): DrawableResource? = TutorArt.bust(tutorName)

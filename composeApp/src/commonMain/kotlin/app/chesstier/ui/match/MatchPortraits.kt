package app.chesstier.ui.match

import app.chesstier.coach.reaction.Expression
import app.chesstier.match.MatchPose
import app.chesstier.resources.Res
import app.chesstier.resources.raffi_angry
import app.chesstier.resources.raffi_celebrating
import app.chesstier.resources.raffi_challenging
import app.chesstier.resources.raffi_confident
import app.chesstier.resources.raffi_neutral
import app.chesstier.resources.raffi_scared
import app.chesstier.resources.raffi_surprised
import app.chesstier.resources.raffi_thinking
import app.chesstier.resources.raffi_welcoming
import app.chesstier.resources.raffi_worried
import app.chesstier.resources.raffi_bust
import app.chesstier.resources.sarah_bust
import app.chesstier.resources.sarah_angry
import app.chesstier.resources.sarah_celebrating
import app.chesstier.resources.sarah_challenging
import app.chesstier.resources.sarah_confident
import app.chesstier.resources.sarah_neutral
import app.chesstier.resources.sarah_scared
import app.chesstier.resources.sarah_surprised
import app.chesstier.resources.sarah_thinking
import app.chesstier.resources.sarah_welcoming
import app.chesstier.resources.sarah_worried
import org.jetbrains.compose.resources.DrawableResource

/**
 * Portrait art per opponent; null means no art yet and the screen keeps the dashed placeholder.
 * [expression] (#622) is the face the reaction engine asks for; without it the pose decides (waiting = neutral, calculating = thinking).
 * A tutor without art for an expression falls back to its neutral one; tutors without any art keep the placeholder.
 */
fun matchPortrait(opponentName: String, pose: MatchPose, expression: Expression? = null): DrawableResource? = when (opponentName) {
    "Sarah" -> sarahFace(expression ?: if (pose == MatchPose.Thinking) Expression.THINKING else Expression.NEUTRAL)
    "Raffi" -> raffiFace(expression ?: if (pose == MatchPose.Thinking) Expression.THINKING else Expression.NEUTRAL)
    else -> null
}

/** All ten faces of Raffi (#583), same set and expression names as Sarah's; every [Expression] has one. */
fun raffiFace(expression: Expression): DrawableResource = when (expression) {
    Expression.NEUTRAL -> Res.drawable.raffi_neutral
    Expression.WELCOMING -> Res.drawable.raffi_welcoming
    Expression.WORRIED -> Res.drawable.raffi_worried
    Expression.SCARED -> Res.drawable.raffi_scared
    Expression.SURPRISED -> Res.drawable.raffi_surprised
    Expression.CELEBRATING -> Res.drawable.raffi_celebrating
    Expression.CONFIDENT -> Res.drawable.raffi_confident
    Expression.CHALLENGING -> Res.drawable.raffi_challenging
    Expression.ANGRY -> Res.drawable.raffi_angry
    Expression.THINKING -> Res.drawable.raffi_thinking
}

/** All ten faces of Sarah (#622); every [Expression] has one. */
fun sarahFace(expression: Expression): DrawableResource = when (expression) {
    Expression.NEUTRAL -> Res.drawable.sarah_neutral
    Expression.WELCOMING -> Res.drawable.sarah_welcoming
    Expression.WORRIED -> Res.drawable.sarah_worried
    Expression.SCARED -> Res.drawable.sarah_scared
    Expression.SURPRISED -> Res.drawable.sarah_surprised
    Expression.CELEBRATING -> Res.drawable.sarah_celebrating
    Expression.CONFIDENT -> Res.drawable.sarah_confident
    Expression.CHALLENGING -> Res.drawable.sarah_challenging
    Expression.ANGRY -> Res.drawable.sarah_angry
    Expression.THINKING -> Res.drawable.sarah_thinking
}

/** Bust (shoulders up) portrait for the lesson match header; null = placeholder box. */
fun lessonBust(tutorName: String): DrawableResource? = when (tutorName) {
    "Sarah" -> Res.drawable.sarah_bust
    "Raffi" -> Res.drawable.raffi_bust
    else -> null
}

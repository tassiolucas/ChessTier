package app.chesstier.ui.badge

import app.chesstier.journey.InsigniaArt
import app.chesstier.ui.TutorArt
import org.jetbrains.compose.resources.DrawableResource

/** Resolves the domain art keys ([InsigniaArt]) into drawables by file name. Null while the opponent has no real art. */
object InsigniaImages {
    fun small(opponentId: String): DrawableResource? = TutorArt.badge(InsigniaArt.smallKey(opponentId))

    fun reward(opponentId: String): DrawableResource? = TutorArt.badge(InsigniaArt.rewardKey(opponentId))
}

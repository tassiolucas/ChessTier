package app.chesstier.ui.badge

import app.chesstier.journey.InsigniaArt
import app.chesstier.resources.Res
import app.chesstier.resources.badge_raffi_reward
import app.chesstier.resources.badge_raffi_small
import app.chesstier.resources.badge_sarah_reward
import app.chesstier.resources.badge_sarah_small
import org.jetbrains.compose.resources.DrawableResource

/** Resolves the domain art keys ([InsigniaArt]) into drawables. Null while the opponent has no real art. */
object InsigniaImages {
    fun small(opponentId: String): DrawableResource? = when (InsigniaArt.smallKey(opponentId)) {
        "badge_sarah_small" -> Res.drawable.badge_sarah_small
        "badge_raffi_small" -> Res.drawable.badge_raffi_small
        else -> null
    }

    fun reward(opponentId: String): DrawableResource? = when (InsigniaArt.rewardKey(opponentId)) {
        "badge_sarah_reward" -> Res.drawable.badge_sarah_reward
        "badge_raffi_reward" -> Res.drawable.badge_raffi_reward
        else -> null
    }
}

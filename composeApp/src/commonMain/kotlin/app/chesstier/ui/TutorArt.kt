package app.chesstier.ui

import app.chesstier.coach.reaction.Expression
import app.chesstier.journey.Roster
import app.chesstier.match.MatchPose
import app.chesstier.resources.Res
import app.chesstier.resources.allDrawableResources
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import org.jetbrains.compose.resources.DrawableResource

/**
 * Tutor art by file-name convention (#583): drop the file in `composeResources/drawable` with the Sarah/Raffi name and every screen uses it,
 * no code change. A tutor without the file gets [TutorPlaceholder] instead.
 *
 * Names (slug = Opponent.id): `<slug>_<expression>` (ten faces, `<slug>_neutral` is the fallback), `<slug>_bust` (lesson header),
 * `<slug>_bust_hd` (Tela das Interações), `<slug>_full_body` (banner), `coach_<slug>` (tutor of the moment), `badge_<slug>_small|reward`.
 * [find] looks a file up by name (without extension); it is a parameter so tests can fake a floor that has (or lacks) art.
 */
class TutorArtCatalog(private val find: (String) -> DrawableResource?) {
    /** Opponent names reach the screens ("Carol"); the file names use the roster id ("carol"). */
    private fun slug(opponentName: String): String = Roster.all.firstOrNull { it.name == opponentName }?.id ?: opponentName.lowercase()

    fun face(opponentName: String, pose: MatchPose, expression: Expression? = null): DrawableResource? {
        val slug = slug(opponentName)
        val wanted = expression ?: if (pose == MatchPose.Thinking) Expression.THINKING else Expression.NEUTRAL
        return find("${slug}_${wanted.id}") ?: find("${slug}_${Expression.NEUTRAL.id}")
    }

    fun bust(opponentName: String): DrawableResource? = find("${slug(opponentName)}_bust")
    fun bustHd(opponentId: String): DrawableResource? = find("${opponentId}_bust_hd")
    fun fullBody(opponentId: String): DrawableResource? = find("${opponentId}_full_body")

    /** Photo of the tutor of the moment; Sarah's is the historical `coach_sara`. */
    fun coach(opponentId: String): DrawableResource? = find("coach_$opponentId") ?: if (opponentId == "sarah") find("coach_sara") else null

    fun badge(key: String): DrawableResource? = find(key)
}

/**
 * Where a square thumbnail anchors the (wider) bust: the top, centered, for every tutor. Raffi's official bust has the crab on the right shoulder, which
 * the centered crop cuts off (claw tip), so his window slides right until head (x 112-250 of 409) and crab (263-354) fit whole (AC-AUL-53).
 */
fun bustThumbnailAlignment(opponentId: String): Alignment = if (opponentId == "raffi") BiasAlignment(0.48f, -1f) else Alignment.TopCenter

/** The app's catalog: every drawable the build packed, by name. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
val TutorArt = TutorArtCatalog { name -> Res.allDrawableResources[name] }

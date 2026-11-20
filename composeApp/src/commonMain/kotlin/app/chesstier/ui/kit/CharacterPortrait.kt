package app.chesstier.ui.kit

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.chesstier.resources.Res
import app.chesstier.resources.allDrawableResources
import app.chesstier.resources.sarah_profile
import app.chesstier.ui.ChessTier
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** Portraits that predate the naming convention. */
private val legacyPortraits: Map<String, DrawableResource> = mapOf("sarah" to Res.drawable.sarah_profile)

/**
 * Portrait of a character by id: `portrait_<id>` (dashes become underscores) in the drawable resources, e.g.
 * `portrait_tutor_tassio.webp`. Adding that file is the whole change to show a photo; without it the
 * portrait stays the empty placeholder (#528).
 */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
fun characterPortraitArt(id: String): DrawableResource? =
    legacyPortraits[id] ?: Res.allDrawableResources["portrait_" + id.replace('-', '_')]

/** Character portrait: the art when there is one, otherwise the DS empty frame (dashed, no text). */
@Composable
fun CharacterPortrait(art: DrawableResource?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit) {
    if (art != null) {
        Image(painterResource(art), null, modifier, contentScale = contentScale)
    } else {
        Box(modifier.dashedBorder(ChessTier.colors.ink)) { Box(Modifier.fillMaxSize()) }
    }
}

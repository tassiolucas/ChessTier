package app.chesstier.ui.home

import app.chesstier.resources.Res
import app.chesstier.resources.opponent_carol_neighborhood
import app.chesstier.resources.opponent_carol_subject
import app.chesstier.resources.opponent_fabiano_neighborhood
import app.chesstier.resources.opponent_fabiano_subject
import app.chesstier.resources.opponent_igor_neighborhood
import app.chesstier.resources.opponent_igor_subject
import app.chesstier.resources.opponent_kamila_neighborhood
import app.chesstier.resources.opponent_kamila_subject
import app.chesstier.resources.opponent_laura_neighborhood
import app.chesstier.resources.opponent_laura_subject
import app.chesstier.resources.opponent_lygia_neighborhood
import app.chesstier.resources.opponent_lygia_subject
import app.chesstier.resources.opponent_raffi_neighborhood
import app.chesstier.resources.opponent_raffi_subject
import app.chesstier.resources.opponent_raphael_neighborhood
import app.chesstier.resources.opponent_raphael_subject
import app.chesstier.resources.opponent_roberto_neighborhood
import app.chesstier.resources.opponent_roberto_subject
import app.chesstier.resources.opponent_sarah_neighborhood
import app.chesstier.resources.opponent_sarah_subject
import app.chesstier.resources.opponent_thiele_neighborhood
import app.chesstier.resources.opponent_thiele_subject
import app.chesstier.resources.opponent_vitor_neighborhood
import app.chesstier.resources.opponent_vitor_subject
import org.jetbrains.compose.resources.StringResource

/** String resources per opponent id (the domain carries only ids). */
internal object OpponentTexts {
    val neighborhood: Map<String, StringResource> = mapOf(
        "sarah" to Res.string.opponent_sarah_neighborhood,
        "raffi" to Res.string.opponent_raffi_neighborhood,
        "carol" to Res.string.opponent_carol_neighborhood,
        "roberto" to Res.string.opponent_roberto_neighborhood,
        "lygia" to Res.string.opponent_lygia_neighborhood,
        "vitor" to Res.string.opponent_vitor_neighborhood,
        "kamila" to Res.string.opponent_kamila_neighborhood,
        "laura" to Res.string.opponent_laura_neighborhood,
        "thiele" to Res.string.opponent_thiele_neighborhood,
        "igor" to Res.string.opponent_igor_neighborhood,
        "raphael" to Res.string.opponent_raphael_neighborhood,
        "fabiano" to Res.string.opponent_fabiano_neighborhood,
    )
    val subject: Map<String, StringResource> = mapOf(
        "sarah" to Res.string.opponent_sarah_subject,
        "raffi" to Res.string.opponent_raffi_subject,
        "carol" to Res.string.opponent_carol_subject,
        "roberto" to Res.string.opponent_roberto_subject,
        "lygia" to Res.string.opponent_lygia_subject,
        "vitor" to Res.string.opponent_vitor_subject,
        "kamila" to Res.string.opponent_kamila_subject,
        "laura" to Res.string.opponent_laura_subject,
        "thiele" to Res.string.opponent_thiele_subject,
        "igor" to Res.string.opponent_igor_subject,
        "raphael" to Res.string.opponent_raphael_subject,
        "fabiano" to Res.string.opponent_fabiano_subject,
    )
}

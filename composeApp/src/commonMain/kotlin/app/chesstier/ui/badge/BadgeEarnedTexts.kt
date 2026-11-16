package app.chesstier.ui.badge

import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.badge_go_carol
import app.chesstier.resources.badge_go_fabiano
import app.chesstier.resources.badge_go_igor
import app.chesstier.resources.badge_go_kamila
import app.chesstier.resources.badge_go_laura
import app.chesstier.resources.badge_go_lygia
import app.chesstier.resources.badge_go_raffi
import app.chesstier.resources.badge_go_raphael
import app.chesstier.resources.badge_go_roberto
import app.chesstier.resources.badge_go_thiele
import app.chesstier.resources.badge_go_vitor
import app.chesstier.resources.insignia_carol_name
import app.chesstier.resources.insignia_fabiano_name
import app.chesstier.resources.insignia_igor_name
import app.chesstier.resources.insignia_kamila_name
import app.chesstier.resources.insignia_laura_name
import app.chesstier.resources.insignia_lygia_name
import app.chesstier.resources.insignia_raffi_name
import app.chesstier.resources.insignia_raphael_name
import app.chesstier.resources.insignia_roberto_name
import app.chesstier.resources.insignia_sarah_name
import app.chesstier.resources.insignia_thiele_name
import app.chesstier.resources.insignia_vitor_name
import app.chesstier.resources.badge_farewell_generic
import app.chesstier.resources.badge_farewell_last
import app.chesstier.resources.badge_farewell_sarah
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** String resources of the insignia screen per opponent id (the domain carries only ids). */
internal object BadgeEarnedTexts {
    private val insigniaNames: Map<String, StringResource> = mapOf(
        "sarah" to Res.string.insignia_sarah_name,
        "raffi" to Res.string.insignia_raffi_name,
        "carol" to Res.string.insignia_carol_name,
        "roberto" to Res.string.insignia_roberto_name,
        "lygia" to Res.string.insignia_lygia_name,
        "vitor" to Res.string.insignia_vitor_name,
        "kamila" to Res.string.insignia_kamila_name,
        "laura" to Res.string.insignia_laura_name,
        "thiele" to Res.string.insignia_thiele_name,
        "igor" to Res.string.insignia_igor_name,
        "raphael" to Res.string.insignia_raphael_name,
        "fabiano" to Res.string.insignia_fabiano_name,
    )

    /** "Seguir para o Píer": the article differs per place, so each stop has its own string. */
    private val goTo: Map<String, StringResource> = mapOf(
        "raffi" to Res.string.badge_go_raffi,
        "carol" to Res.string.badge_go_carol,
        "roberto" to Res.string.badge_go_roberto,
        "lygia" to Res.string.badge_go_lygia,
        "vitor" to Res.string.badge_go_vitor,
        "kamila" to Res.string.badge_go_kamila,
        "laura" to Res.string.badge_go_laura,
        "thiele" to Res.string.badge_go_thiele,
        "igor" to Res.string.badge_go_igor,
        "raphael" to Res.string.badge_go_raphael,
        "fabiano" to Res.string.badge_go_fabiano,
    )

    fun insigniaName(opponentId: String): StringResource = getValue(insigniaNames, opponentId)

    fun goTo(opponentId: String): StringResource = getValue(goTo, opponentId)

    /** The tutor's goodbye line; [nextName] is the next floor's tutor, null after the last floor. */
    @androidx.compose.runtime.Composable
    fun farewell(opponentId: String, nextName: String?): String = when {
        nextName == null -> stringResource(Res.string.badge_farewell_last)
        opponentId == "sarah" -> stringResource(Res.string.badge_farewell_sarah)
        else -> stringResource(Res.string.badge_farewell_generic, nextName)
    }

    fun opponentName(opponentId: String): String = checkNotNull(Roster.byId(opponentId)) { "unknown opponent $opponentId" }.name

    private fun getValue(map: Map<String, StringResource>, id: String): StringResource =
        checkNotNull(map[id]) { "no badge text for opponent $id" }
}

package app.chesstier.ui.academy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.academy.AcademyAreaId
import app.chesstier.resources.Res
import app.chesstier.resources.academy_home_coming_soon
import app.chesstier.ui.ChessTier
import app.chesstier.ui.FullScreenFrame
import org.jetbrains.compose.resources.stringResource

/** A study area's screen. [itemId] is set when "Continuar de onde parou" reopens the last item. */
typealias AcademyAreaScreen = @Composable (itemId: String?, onBack: () -> Unit, direct: Boolean) -> Unit

/**
 * The only place an area's screen is plugged into the Academia (next to `registeredAcademyAreas` in shared).
 * An id with no entry opens "Em breve".
 */
val academyAreaScreens: Map<AcademyAreaId, AcademyAreaScreen> = mapOf(
    AcademyAreaId.MIDDLEGAME to { itemId, onBack, direct -> MiddlegameRoute(itemId, onBack, direct) },
    AcademyAreaId.ENDGAMES to { itemId, onBack, direct -> app.chesstier.ui.academy.endgames.EndgamesRoute(itemId, onBack, direct) },
)

@Composable
fun AcademyAreaRoute(areaId: String, itemId: String?, onBack: () -> Unit, direct: Boolean = false) {
    val screen = AcademyAreaId.fromKey(areaId)?.let { academyAreaScreens[it] }
    if (screen != null) {
        screen(itemId, onBack, direct)
    } else {
        FullScreenFrame(onBack) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(Res.string.academy_home_coming_soon), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
            }
        }
    }
}

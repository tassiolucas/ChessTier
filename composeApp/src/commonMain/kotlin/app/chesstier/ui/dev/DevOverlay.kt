package app.chesstier.ui.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.resources.*
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import org.jetbrains.compose.resources.stringResource

/** The confirmation after a shake. The "DEV MODE" band is not here: it is a row of the main column ([DevBand], #894), so it reserves its own space. */
@Composable
fun DevOverlay(facade: TrainingFacade) {
    val asking by facade.devPrompt.collectAsState()
    if (!asking) return
    DevConfirm(onYes = { facade.confirmDevMode() }, onNo = { facade.declineDevMode() })
}

/**
 * The "DEV MODE" band with the off button, as the first row of the main column while the mode is on (#894): the content starts below it,
 * in portrait and landscape. It pays the top system inset ([insets]) itself; the caller consumes that inset for the content under it.
 */
@Composable
fun DevBand(facade: TrainingFacade, insets: WindowInsets = WindowInsets.statusBars) {
    val on by facade.devMode.collectAsState()
    if (on) DevBanner(onOff = { facade.disableDevMode() }, insets = insets)
}

@Composable
internal fun DevBanner(onOff: () -> Unit, modifier: Modifier = Modifier, insets: WindowInsets = WindowInsets.statusBars) {
    Row(
        modifier.fillMaxWidth().background(Color(0xFFC62828)).windowInsetsPadding(insets.only(WindowInsetsSides.Top)).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(Res.string.dev_badge), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text(
            stringResource(Res.string.dev_off),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onOff).padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
internal fun DevConfirm(onYes: () -> Unit, onNo: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).clickable(onClick = onNo), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp).background(Color.White, RoundedCornerShape(16.dp)).clickable { }.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(Res.string.dev_confirm_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Text(stringResource(Res.string.dev_confirm_body), fontSize = 14.sp, color = Color.Black)
            ChessButton(stringResource(Res.string.dev_confirm_yes), ButtonKind.Primary, onYes, Modifier.fillMaxWidth())
            ChessButton(stringResource(Res.string.dev_confirm_no), ButtonKind.Secondary, onNo, Modifier.fillMaxWidth())
        }
    }
}

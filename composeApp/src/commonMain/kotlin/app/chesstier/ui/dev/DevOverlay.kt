package app.chesstier.ui.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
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

/** Fixed "DEV MODE" band over every screen while the mode is on, with the off button; the confirmation after a shake. */
@Composable
fun DevOverlay(facade: TrainingFacade) {
    val on by facade.devMode.collectAsState()
    val asking by facade.devPrompt.collectAsState()
    if (!on && !asking) return
    Box(Modifier.fillMaxSize()) {
        if (on) DevBanner(onOff = { facade.disableDevMode() }, Modifier.align(Alignment.TopCenter))
        if (asking) DevConfirm(onYes = { facade.confirmDevMode() }, onNo = { facade.declineDevMode() })
    }
}

@Composable
internal fun DevBanner(onOff: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(Color(0xFFC62828)).statusBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp),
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

package app.chesstier.ui.dev

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.resources.*
import app.chesstier.trail.Trail
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** "DEV" tag while dev mode is on, plus the panel when the shake just opened it. Nothing when off (release never turns it on). */
@Composable
fun DevOverlay(facade: TrainingFacade) {
    val on by facade.devMode.collectAsState()
    if (!on) return
    val panel by facade.devPanelOpen.collectAsState()
    Box(Modifier.fillMaxSize()) {
        Text(
            stringResource(Res.string.dev_badge),
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 8.dp)
                .background(Color(0xFFC62828), RoundedCornerShape(6.dp))
                .clickable { facade.onDevShake() }
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
        if (panel) DevPanel(facade)
    }
}

@Composable
private fun DevPanel(facade: TrainingFacade) {
    val scope = rememberCoroutineScope()
    val stops = Trail.SARAH.stops.size
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)).clickable { facade.closeDevPanel() }, contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp).background(Color.White, RoundedCornerShape(16.dp)).clickable { }.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(Res.string.dev_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            ChessButton(stringResource(Res.string.dev_unlock_trail), ButtonKind.Primary, { scope.launch { facade.devCompleteTrailUpTo(stops - 1) } }, Modifier.fillMaxWidth())
            ChessButton(stringResource(Res.string.dev_unlock_boss), ButtonKind.Primary, { scope.launch { facade.devCompleteTrailUpTo(stops) } }, Modifier.fillMaxWidth())
            ChessButton(stringResource(Res.string.dev_reset_trail), ButtonKind.Secondary, { scope.launch { facade.devResetTrail() } }, Modifier.fillMaxWidth())
            ChessButton(stringResource(Res.string.dev_unlock_floors), ButtonKind.Primary, { scope.launch { facade.devUnlockAllFloors() } }, Modifier.fillMaxWidth())
            ChessButton(stringResource(Res.string.dev_close), ButtonKind.Secondary, { facade.closeDevPanel() }, Modifier.fillMaxWidth())
            ChessButton(stringResource(Res.string.dev_off), ButtonKind.Text, { facade.disableDevMode() }, Modifier.fillMaxWidth())
        }
    }
}

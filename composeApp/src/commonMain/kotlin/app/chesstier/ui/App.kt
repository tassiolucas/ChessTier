package app.chesstier.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade

expect fun createDefaultFacade(): TrainingFacade

enum class AppTab(val label: String, val icon: LineIconKind) {
    Home("Hoje", LineIconKind.Home),
    Play("Jogar", LineIconKind.Play),
    Train("Evolução", LineIconKind.Train),
    Lessons("Biblioteca", LineIconKind.Lessons),
}

@Composable
fun ChessTierApp(
    facade: TrainingFacade,
    onConnectBoard: (() -> Unit)? = null,
    initialTab: AppTab = AppTab.Play,
    introEnabled: Boolean = true,
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var introDismissed by rememberSaveable { mutableStateOf(!introEnabled) }
    val profile by facade.profile.collectAsState()
    val atelierPieces = rememberAtelierPieces()
    val connect: () -> Unit = onConnectBoard ?: { }
    val coach = CoachCharacters.byId(profile.coachId)
    LaunchedEffect(coach.id) { facade.setVoice(coach.voice.toVoiceSpec()) }

    ChessTierTheme {
      androidx.compose.runtime.CompositionLocalProvider(
        LocalChessStyle provides ChessStyles.byId(profile.boardStyle).copy(pieces = atelierPieces),
        LocalCoach provides CoachCharacters.byId(profile.coachId),
      ) {
        PaperBackground {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout)) {
                    when (tab) {
                        AppTab.Home -> HomeScreen(facade, onPlay = { tab = AppTab.Play }, onConnectBoard = connect)
                        AppTab.Play -> PlayScreen(
                            facade = facade,
                            onConnectBoard = connect,
                            showIntro = !introDismissed && profile.gamesPlayed == 0,
                            onIntroDismissed = { introDismissed = true },
                            onOpenLesson = { tab = AppTab.Lessons },
                        )
                        AppTab.Train -> TrainScreen(facade)
                        AppTab.Lessons -> LessonsScreen()
                    }
                }
                BottomTabs(tab) { tab = it }
            }
        }
      }
    }
}

@Composable
private fun BottomTabs(current: AppTab, onSelect: (AppTab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(ChessTier.colors.bubble)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(ChessTier.colors.line))
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            for (t in AppTab.entries) {
                val color = if (t == current) ChessTier.colors.accent else ChessTier.colors.ink
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(if (t == current) ChessTier.colors.bubble else ChessTier.colors.bubble)
                        .selectable(selected = t == current, role = Role.Tab, onClick = { onSelect(t) })
                        .padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LineIcon(t.icon, color, size = 20.dp)
                    Text(t.label, style = MaterialTheme.typography.labelMedium.copy(color = color, fontSize = 13.sp))
                }
            }
        }
    }
}

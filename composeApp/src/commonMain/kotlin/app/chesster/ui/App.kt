package app.chesster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesster.MoveHighlight
import app.chesster.TrainingFacade
import app.chesster.board.BoardPhase
import app.chesster.chess.BoardOrientation
import app.chesster.chess.algebraicTokens
import app.chesster.chess.detectStartingOrientation
import app.chesster.chess.placementAfterPlies
import app.chesster.chess.rotatePlacement180
import app.chesster.engine.EngineKind
import app.chesster.engine.OPPONENT_ELO_MAX
import app.chesster.engine.PLAYER_ELO_MAX
import app.chesster.engine.opponentFor
import app.chesster.game.PlayerColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

expect fun createDefaultFacade(): TrainingFacade

private val ScreenBg = Color(0xFF101114)
private val PanelBg = Color(0xFF2C3344)
private val ClockBlue = Color(0xFF3B6FF5)
private val BarButton = Color(0xFF1C212B)
private val MoveGold = Color(0xFFF0C14A)
private val Muted = Color(0xFFB7BDC9)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChessTerApp(
    facade: TrainingFacade,
    onConnectBoard: (() -> Unit)? = null,
) {
    val profile by facade.profile.collectAsState()
    val coach by facade.coachText.collectAsState()
    val prompt by facade.prompt.collectAsState()
    val link by facade.link.collectAsState()
    val placement by facade.placement.collectAsState()
    val userColor by facade.userColor.collectAsState()
    val highlight by facade.highlight.collectAsState()
    val gameOrientation by facade.orientation.collectAsState()
    val match by facade.match.collectAsState()
    val orientation = gameOrientation ?: placement?.let(::detectStartingOrientation)
    var reviewPly by remember { mutableIntStateOf(-1) }
    var whiteMs by remember { mutableLongStateOf(0L) }
    var blackMs by remember { mutableLongStateOf(0L) }
    var lightHintOnBoard by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var uci by remember { mutableStateOf("e2e4") }
    val scope = rememberCoroutineScope()

    val liveCount = match.uciMoves.size
    val shownPly = when {
        reviewPly < 0 -> liveCount
        else -> reviewPly.coerceIn(0, liveCount)
    }
    val followingLive = shownPly == liveCount
    val tokens = remember(match.uciMoves) { algebraicTokens(match.uciMoves) }
    val shownPlacement = if (followingLive) {
        placement
    } else {
        val gameSpace = placementAfterPlies(match.uciMoves, shownPly)
        if (orientation == BoardOrientation.Rotated) rotatePlacement180(gameSpace) else gameSpace
    }
    val shownHighlight = if (!followingLive && shownPly > 0) {
        val uciMove = match.uciMoves[shownPly - 1]
        MoveHighlight(uciMove.substring(0, 2), uciMove.substring(2, 4), awaitingBoard = false)
    } else {
        highlight
    }

    LaunchedEffect(match.playing) {
        if (match.playing) {
            whiteMs = 0L
            blackMs = 0L
            reviewPly = -1
        }
    }
    LaunchedEffect(match.playing, match.sideToMove, liveCount) {
        if (!match.playing) return@LaunchedEffect
        while (true) {
            delay(1000)
            if (match.sideToMove == 'w') whiteMs += 1000 else blackMs += 1000
        }
    }
    LaunchedEffect(liveCount) {
        if (reviewPly > liveCount) reviewPly = -1
    }

    val userIsBlack = userColor == PlayerColor.BLACK
    val topMillis = if (userIsBlack) whiteMs else blackMs
    val bottomMillis = if (userIsBlack) blackMs else whiteMs
    val spec = opponentFor(profile.engineElo)
    val opponentName = when (spec.kind) {
        EngineKind.HUMAN_MAIA -> "Maia ${spec.maiaBin}"
        EngineKind.STOCKFISH -> if (spec.elo < 1100) "Stockfish" else "Stockfish ${spec.elo}"
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ScreenBg)
                .safeDrawingPadding(),
        ) {
            TopBar(
                connected = link.phase == BoardPhase.Connected,
                onBack = { scope.launch { facade.endMatch() } },
            )
            PlayerStrip(
                name = opponentName,
                clock = formatClock(topMillis),
                avatar = Color(0xFF5C6570),
                label = "M",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                ChessBoardView(
                    placement = shownPlacement,
                    userColor = userColor,
                    orientation = orientation,
                    highlight = shownHighlight,
                    modifier = Modifier.fillMaxHeight().aspectRatio(1f),
                )
            }
            PlayerStrip(
                name = profile.name,
                clock = formatClock(bottomMillis),
                avatar = Color(0xFF3A3F48),
                label = profile.name.take(1).uppercase(),
            )
            HistoryPanel(
                prompt = prompt,
                coach = coach,
                tokens = tokens,
                shownPly = shownPly,
                reviewing = !followingLive,
                onSelect = { ply -> reviewPly = if (ply == liveCount) -1 else ply },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .padding(horizontal = 12.dp),
            )
            BottomBar(
                canBack = shownPly > 0,
                canForward = !followingLive,
                hintOnBoard = lightHintOnBoard,
                onBack = {
                    val current = if (reviewPly < 0) liveCount else reviewPly
                    reviewPly = (current - 1).coerceAtLeast(0)
                },
                onForward = {
                    val current = if (reviewPly < 0) liveCount else reviewPly
                    reviewPly = if (current + 1 >= liveCount) -1 else current + 1
                },
                onToggleHintLeds = { lightHintOnBoard = it },
                onHint = {
                    reviewPly = -1
                    scope.launch { facade.requestHint(lightHintOnBoard) }
                },
                onMenu = { menuOpen = true },
            )
        }

        if (menuOpen) {
            ModalBottomSheet(onDismissRequest = { menuOpen = false }) {
                MatchMenu(
                    facade = facade,
                    playing = match.playing,
                    uci = uci,
                    onUci = { uci = it },
                    onConnectBoard = onConnectBoard,
                    onClose = { menuOpen = false },
                )
            }
        }
    }
}

@Composable
private fun TopBar(connected: Boolean, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarIconButton(onClick = onBack) { Chevron(left = true, color = Color.White) }
        Text(
            "Partida",
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            BluetoothMark(connected)
        }
    }
}

@Composable
private fun PlayerStrip(name: String, clock: String, avatar: Color, label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(avatar),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            clock,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(ClockBlue)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryPanel(
    prompt: String,
    coach: String,
    tokens: List<app.chesster.chess.AlgebraicToken>,
    shownPly: Int,
    reviewing: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PanelBg)
            .verticalScroll(scroll)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (prompt.isNotBlank()) {
            Text(prompt, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
        if (coach.isNotBlank()) {
            Text(coach, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        if (reviewing) {
            Text("Revendo o lance na tela. O tabuleiro físico não muda.", color = MoveGold, fontSize = 12.sp)
        }
        if (tokens.isEmpty()) {
            Spacer(Modifier.height(8.dp))
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (token in tokens) {
                    if (token.ply % 2 == 1) {
                        Text("${token.ply / 2 + 1}.", color = Muted)
                    }
                    Text(
                        token.san,
                        color = if (token.ply == shownPly) MoveGold else Color.White,
                        fontWeight = if (token.ply == shownPly) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelect(token.ply) }
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBar(
    canBack: Boolean,
    canForward: Boolean,
    hintOnBoard: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onToggleHintLeds: (Boolean) -> Unit,
    onHint: () -> Unit,
    onMenu: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarIconButton(onClick = onBack, enabled = canBack) {
            Chevron(left = true, color = if (canBack) Color.White else Muted)
        }
        BarIconButton(onClick = onForward, enabled = canForward) {
            Chevron(left = false, color = if (canForward) Color.White else Muted)
        }
        Switch(checked = hintOnBoard, onCheckedChange = onToggleHintLeds)
        BarIconButton(onClick = onHint) { Lightbulb() }
        BarIconButton(onClick = onMenu) { MenuMark() }
    }
}

@Composable
private fun MatchMenu(
    facade: TrainingFacade,
    playing: Boolean,
    uci: String,
    onUci: (String) -> Unit,
    onConnectBoard: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val profile by facade.profile.collectAsState()
    val link by facade.link.collectAsState()
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Partida", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                onClose()
                scope.launch { facade.startGame(PlayerColor.WHITE) }
            }) { Text("Brancas") }
            Button(onClick = {
                onClose()
                scope.launch { facade.startGame(PlayerColor.BLACK) }
            }) { Text("Pretas") }
            if (playing) {
                FilledTonalButton(onClick = {
                    onClose()
                    scope.launch { facade.endMatch() }
                }) { Text("Desistir") }
            }
        }
        Text("Tabuleiro", style = MaterialTheme.typography.titleSmall)
        Text(link.message, color = Muted, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val connect = onConnectBoard
                if (connect != null) connect() else scope.launch { facade.connectBoard() }
            }) { Text("Conectar") }
            FilledTonalButton(onClick = {
                scope.launch { facade.disconnectBoard() }
            }) { Text("Desconectar") }
        }
        Text("Nível", style = MaterialTheme.typography.titleSmall)
        EloSlider(
            label = "Seu Elo",
            value = profile.estimatedRating,
            min = 0,
            max = PLAYER_ELO_MAX,
            onCommit = { scope.launch { facade.setPlayerElo(it) } },
        )
        EloSlider(
            label = "Oponente",
            value = profile.engineElo,
            min = 0,
            max = OPPONENT_ELO_MAX,
            captionFor = { opponentFor(it).caption },
            onCommit = { scope.launch { facade.setOpponentElo(it) } },
        )
        if (facade.simulatorAvailable) {
            OutlinedTextField(
                value = uci,
                onValueChange = onUci,
                label = { Text("Lance UCI (simulador)") },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = {
                scope.launch { runCatching { facade.simulateUci(uci) } }
            }) { Text("Enviar lance") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BarIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(BarButton)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun Chevron(left: Boolean, color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val s = size.minDimension
        val stroke = s * 0.12f
        val mid = s / 2f
        if (left) {
            drawLine(color, Offset(s * 0.68f, s * 0.18f), Offset(s * 0.32f, mid), stroke, StrokeCap.Round)
            drawLine(color, Offset(s * 0.32f, mid), Offset(s * 0.68f, s * 0.82f), stroke, StrokeCap.Round)
        } else {
            drawLine(color, Offset(s * 0.32f, s * 0.18f), Offset(s * 0.68f, mid), stroke, StrokeCap.Round)
            drawLine(color, Offset(s * 0.68f, mid), Offset(s * 0.32f, s * 0.82f), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun Lightbulb() {
    Canvas(Modifier.size(18.dp)) {
        val s = size.minDimension
        drawCircle(Color.White, radius = s * 0.28f, center = Offset(s / 2f, s * 0.38f))
        drawLine(Color.White, Offset(s * 0.38f, s * 0.72f), Offset(s * 0.62f, s * 0.72f), s * 0.08f, StrokeCap.Round)
        drawLine(Color.White, Offset(s * 0.42f, s * 0.84f), Offset(s * 0.58f, s * 0.84f), s * 0.08f, StrokeCap.Round)
    }
}

@Composable
private fun MenuMark() {
    Canvas(Modifier.size(18.dp)) {
        val s = size.minDimension
        val stroke = s * 0.1f
        listOf(0.28f, 0.5f, 0.72f).forEach { y ->
            drawLine(Color.White, Offset(s * 0.18f, s * y), Offset(s * 0.82f, s * y), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun BluetoothMark(connected: Boolean) {
    val color = if (connected) ClockBlue else Muted
    Canvas(Modifier.size(20.dp)) {
        val s = size.minDimension
        val stroke = s * 0.08f
        drawLine(color, Offset(s * 0.48f, s * 0.08f), Offset(s * 0.48f, s * 0.92f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.48f, s * 0.08f), Offset(s * 0.78f, s * 0.32f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.78f, s * 0.32f), Offset(s * 0.22f, s * 0.68f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.22f, s * 0.32f), Offset(s * 0.78f, s * 0.68f), stroke, StrokeCap.Round)
        drawLine(color, Offset(s * 0.78f, s * 0.68f), Offset(s * 0.48f, s * 0.92f), stroke, StrokeCap.Round)
    }
}

private fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val minutes = total / 60
    val seconds = total % 60
    return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
}

@Composable
private fun EloSlider(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    onCommit: (Int) -> Unit,
    caption: String? = null,
    captionFor: ((Int) -> String)? = null,
) {
    var sliding by remember(value) { mutableStateOf(value.toFloat()) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${sliding.toInt()}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = sliding,
            onValueChange = { sliding = it },
            onValueChangeFinished = { onCommit(sliding.toInt()) },
            valueRange = min.toFloat()..max.toFloat(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FilledTonalButton(onClick = {
                val next = (sliding.toInt() - 25).coerceIn(min, max)
                sliding = next.toFloat()
                onCommit(next)
            }) { Text("− 25") }
            FilledTonalButton(onClick = {
                val next = (sliding.toInt() + 25).coerceIn(min, max)
                sliding = next.toFloat()
                onCommit(next)
            }) { Text("+ 25") }
        }
        val live = captionFor?.invoke(sliding.toInt()) ?: caption
        if (live != null) {
            Text(live, style = MaterialTheme.typography.bodySmall)
        }
    }
}

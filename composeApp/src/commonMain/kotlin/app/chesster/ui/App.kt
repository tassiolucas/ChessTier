package app.chesster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesster.resources.Res
import app.chesster.resources.coach
import org.jetbrains.compose.resources.painterResource
import app.chesster.MoveHighlight
import app.chesster.PrepPhase
import app.chesster.TrainingFacade
import app.chesster.board.BoardPhase
import app.chesster.chess.ChessGame
import app.chesster.chess.algebraicTokens
import app.chesster.chess.placementAfterPlies
import app.chesster.engine.EngineKind
import app.chesster.engine.PLAYER_ELO_MAX
import app.chesster.engine.STOCKFISH_ELO_MIN
import app.chesster.engine.botMatchSettings
import app.chesster.engine.engineDisplayName
import app.chesster.engine.maiaBinFor
import app.chesster.game.PlayerColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

expect fun createDefaultFacade(): TrainingFacade

private val Paper = Color(0xFFE9DCC8)
private val Ink = Color(0xFF2A241C)
private val Card = Color(0xFFF7F1E6)
private val Edge = Color(0xFFCDBBA3)
private val Accent = Color(0xFF8C3A32)
private val Muted = Color(0xFF7A6A58)

private val PaperColors = lightColorScheme(
    primary = Accent,
    onPrimary = Card,
    secondary = Ink,
    onSecondary = Card,
    background = Paper,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
    surfaceVariant = Paper,
    onSurfaceVariant = Muted,
    outline = Edge,
    error = Accent,
    onError = Card,
)

private val PaperTypography: Typography = Typography().let { base ->
    base.copy(
        headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
        titleMedium = base.titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal),
    )
}

private enum class AppScreen { Home, BotSetup, Game }

private enum class SetupEngine { Maia, Stockfish, Lc0 }

@Composable
fun ChessTerApp(
    facade: TrainingFacade,
    onConnectBoard: (() -> Unit)? = null,
) {
    var screen by remember { mutableStateOf(AppScreen.Home) }
    val scope = rememberCoroutineScope()
    MaterialTheme(colorScheme = PaperColors, typography = PaperTypography) {
        Surface(modifier = Modifier.fillMaxSize(), color = Paper, contentColor = Ink) {
        when (screen) {
            AppScreen.Home -> HomeScreen(onPlayBot = { screen = AppScreen.BotSetup })
            AppScreen.BotSetup -> BotSetupScreen(
                facade = facade,
                onBack = { screen = AppScreen.Home },
                onGameStarted = { screen = AppScreen.Game },
            )
            AppScreen.Game -> GameScreen(
                facade = facade,
                onConnectBoard = onConnectBoard,
                onLeave = {
                    scope.launch {
                        facade.endMatch()
                        screen = AppScreen.BotSetup
                    }
                },
            )
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GameScreen(
    facade: TrainingFacade,
    onConnectBoard: (() -> Unit)?,
    onLeave: () -> Unit,
) {
    val profile by facade.profile.collectAsState()
    val coach by facade.coachText.collectAsState()
    val prompt by facade.prompt.collectAsState()
    val link by facade.link.collectAsState()
    val userColor by facade.userColor.collectAsState()
    val highlight by facade.highlight.collectAsState()
    val match by facade.match.collectAsState()
    val activeEngine by facade.activeEngine.collectAsState()
    var reviewPly by remember { mutableIntStateOf(-1) }
    var selectedSquare by remember { mutableStateOf<String?>(null) }
    var promotionFromTo by remember { mutableStateOf<Pair<String, String>?>(null) }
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
        match.fen.substringBefore(' ')
    } else {
        placementAfterPlies(match.uciMoves, shownPly)
    }
    val userTurn = match.playing && followingLive && when (userColor) {
        PlayerColor.WHITE -> match.sideToMove == 'w'
        PlayerColor.BLACK -> match.sideToMove == 'b'
        null -> false
    }
    val legalMoves = remember(match.fen) {
        runCatching { ChessGame.fromFen(match.fen).legalMoves() }.getOrDefault(emptyList())
    }
    val targetSquares = selectedSquare?.let { from ->
        legalMoves.filter { it.from == from }.map { it.to }.toSet()
    } ?: emptySet()
    fun pieceAt(square: String): Char? {
        if (square.length < 2) return null
        val file = square[0] - 'a'
        val rankRow = 8 - (square[1] - '0')
        val rows = shownPlacement.split("/")
        val row = rows.getOrNull(rankRow) ?: return null
        var cursor = 0
        for (symbol in row) {
            if (symbol.isDigit()) {
                cursor += symbol.digitToInt()
            } else {
                if (cursor == file) return symbol
                cursor++
            }
        }
        return null
    }
    fun ownPiece(square: String): Boolean {
        val piece = pieceAt(square) ?: return false
        return if (match.sideToMove == 'w') piece.isUpperCase() else piece.isLowerCase()
    }
    fun playChoice(from: String, to: String, promotion: Char?) {
        val move = legalMoves.firstOrNull { it.from == from && it.to == to && it.promotion == promotion }
            ?: legalMoves.firstOrNull { it.from == from && it.to == to }
            ?: return
        selectedSquare = null
        promotionFromTo = null
        scope.launch { facade.playOnScreen(move) }
    }
    fun tryScreenMove(from: String, to: String) {
        val options = legalMoves.filter { it.from == from && it.to == to }
        when {
            options.isEmpty() -> selectedSquare = if (ownPiece(from)) from else null
            options.mapNotNull { it.promotion }.distinct().size > 1 -> promotionFromTo = from to to
            else -> playChoice(from, to, options.first().promotion)
        }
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
        selectedSquare = null
        promotionFromTo = null
    }

    val userIsBlack = userColor == PlayerColor.BLACK
    val topMillis = if (userIsBlack) whiteMs else blackMs
    val bottomMillis = if (userIsBlack) blackMs else whiteMs
    val opponentName = activeEngine?.let(::engineDisplayName) ?: "Oponente"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .safeDrawingPadding(),
    ) {
        TopBar(
            title = "Partida",
            connected = link.phase == BoardPhase.Connected,
            onBack = onLeave,
        )
        CoachRow(
            prompt = prompt,
            coach = coach,
            canReviewBack = shownPly > 0,
            onHint = {
                reviewPly = -1
                scope.launch { facade.requestHint(lightHintOnBoard) }
            },
            onReviewBack = {
                val current = if (reviewPly < 0) liveCount else reviewPly
                reviewPly = (current - 1).coerceAtLeast(0)
            },
            onMenu = { menuOpen = true },
        )
        PlayerStrip(
            name = opponentName,
            clock = formatClock(topMillis),
            avatar = Accent,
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
                highlight = shownHighlight,
                interactive = userTurn && promotionFromTo == null,
                selectedSquare = if (userTurn) selectedSquare else null,
                targetSquares = if (userTurn) targetSquares else emptySet(),
                onTapSquare = { square ->
                    val selected = selectedSquare
                    when {
                        selected == null -> if (ownPiece(square)) selectedSquare = square
                        selected == square -> selectedSquare = null
                        square in targetSquares -> tryScreenMove(selected, square)
                        else -> selectedSquare = if (ownPiece(square)) square else null
                    }
                },
                onDrop = { from, to ->
                    if (to == from) {
                        selectedSquare = if (selectedSquare == from) null else from
                    } else {
                        tryScreenMove(from, to)
                    }
                },
                modifier = Modifier.fillMaxHeight().aspectRatio(1f),
            )
        }
        PlayerStrip(
            name = profile.name,
            clock = formatClock(bottomMillis),
            avatar = Ink,
            label = profile.name.take(1).uppercase(),
        )
        HistoryPanel(
            tokens = tokens,
            shownPly = shownPly,
            reviewing = !followingLive,
            canForward = !followingLive,
            onSelect = { ply -> reviewPly = if (ply == liveCount) -1 else ply },
            onForward = {
                val current = if (reviewPly < 0) liveCount else reviewPly
                reviewPly = if (current + 1 >= liveCount) -1 else current + 1
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
        }

        if (menuOpen) {
            ModalBottomSheet(
                onDismissRequest = { menuOpen = false },
                containerColor = Card,
            ) {
                MatchMenu(
                    facade = facade,
                    playing = match.playing,
                    uci = uci,
                    onUci = { uci = it },
                    hintOnBoard = lightHintOnBoard,
                    onToggleHintLeds = { lightHintOnBoard = it },
                    onConnectBoard = onConnectBoard,
                    onClose = { menuOpen = false },
                )
            }
        }
        promotionFromTo?.let { (from, to) ->
            AlertDialog(
                onDismissRequest = { promotionFromTo = null },
                title = { Text("Promoção") },
                text = {
                    Text("O peão chegou na última fileira. Escolha a peça.")
                },
                confirmButton = {
                    TextButton(onClick = { playChoice(from, to, 'q') }) { Text("Dama") }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { playChoice(from, to, 'r') }) { Text("Torre") }
                        TextButton(onClick = { playChoice(from, to, 'b') }) { Text("Bispo") }
                        TextButton(onClick = { playChoice(from, to, 'n') }) { Text("Cavalo") }
                    }
                },
            )
        }
}

@Composable
private fun HomeScreen(onPlayBot: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("ChessTer", color = Ink, style = MaterialTheme.typography.headlineMedium)
        Text("Escolha um modo", color = Muted, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        ModeCard(
            title = "Contra o bot",
            subtitle = "Maia ou Stockfish, no tabuleiro ou no simulador.",
            enabled = true,
            onClick = onPlayBot,
        )
        ModeCard(
            title = "Análise",
            subtitle = "em breve",
            enabled = false,
            onClick = {},
        )
        ModeCard(
            title = "Dois no tabuleiro",
            subtitle = "em breve",
            enabled = false,
            onClick = {},
        )
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, if (enabled) Ink else Edge, RoundedCornerShape(16.dp))
            .background(if (enabled) Card else Paper)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            title,
            color = if (enabled) Ink else Muted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
        )
        Text(subtitle, color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BotSetupScreen(
    facade: TrainingFacade,
    onBack: () -> Unit,
    onGameStarted: () -> Unit,
) {
    val profile by facade.profile.collectAsState()
    val initialized by facade.initialized.collectAsState()
    val prep by facade.prep.collectAsState()
    val link by facade.link.collectAsState()
    val scope = rememberCoroutineScope()
    var engine by remember { mutableStateOf(SetupEngine.Maia) }
    var level by remember { mutableIntStateOf(5) }
    var touched by remember { mutableStateOf(false) }
    var setupEpoch by remember { mutableIntStateOf(0) }
    LaunchedEffect(initialized) {
        if (!initialized) return@LaunchedEffect
        if (!touched) {
            engine = if (profile.engineKind == EngineKind.STOCKFISH.name) SetupEngine.Stockfish else SetupEngine.Maia
            level = ((maiaBinFor(profile.engineElo) - 1100) / 100) + 1
        }
        setupEpoch += 1
    }
    var color by remember { mutableStateOf<PlayerColor?>(null) }
    var depth by remember { mutableIntStateOf(12) }
    var starting by remember { mutableStateOf(false) }
    var startError by remember { mutableStateOf<String?>(null) }
    val rating = 1000 + level.coerceIn(1, 9) * 100
    val kind = when (engine) {
        SetupEngine.Maia -> EngineKind.HUMAN_MAIA
        SetupEngine.Stockfish -> EngineKind.STOCKFISH
        SetupEngine.Lc0 -> null
    }

    LaunchedEffect(setupEpoch, engine, level) {
        if (setupEpoch == 0) return@LaunchedEffect
        val selected = kind ?: return@LaunchedEffect
        startError = null
        facade.prepareEngine(botMatchSettings(selected, rating, depth))
    }

    val filesReady = setupEpoch > 0 && (!facade.downloadsEngine || prep.phase == PrepPhase.Ready)
    val canStart = kind != null && filesReady && !starting
    val depthEnabled = engine == SetupEngine.Stockfish
    val levelCaption = when (engine) {
        SetupEngine.Maia -> "Maia $rating"
        SetupEngine.Stockfish -> {
            val limited = rating.coerceIn(STOCKFISH_ELO_MIN, 3190)
            if (limited == rating) "Stockfish $rating" else "Stockfish limitado a $limited"
        }
        SetupEngine.Lc0 -> "Esta aba não inicia partida"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .safeDrawingPadding(),
    ) {
        TopBar(
            title = "Contra o bot",
            connected = link.phase == BoardPhase.Connected,
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, Edge, RoundedCornerShape(24.dp))
                    .background(Card)
                    .padding(4.dp),
            ) {
                for (option in SetupEngine.entries) {
                    val selected = engine == option
                    val label = when (option) {
                        SetupEngine.Maia -> "Maia"
                        SetupEngine.Stockfish -> "Stockfish"
                        SetupEngine.Lc0 -> "Lc0"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) Accent else Color.Transparent)
                            .clickable {
                                touched = true
                                engine = option
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            color = if (selected) Card else Ink,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            SetupSection(title = "Variante") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Padrão", selected = true, onClick = {})
                    ChoiceChip("Chess960", selected = false, enabled = false, onClick = {})
                    ChoiceChip("Editor", selected = false, enabled = false, onClick = {})
                }
            }
            SetupSection(title = "Cor") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Aleatório", selected = color == null, onClick = { color = null })
                    ChoiceChip("Brancas", selected = color == PlayerColor.WHITE, onClick = { color = PlayerColor.WHITE })
                    ChoiceChip("Pretas", selected = color == PlayerColor.BLACK, onClick = { color = PlayerColor.BLACK })
                }
            }
            SetupSection(title = "Nível") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (index in 1..9) {
                        ChoiceChip(
                            label = index.toString(),
                            selected = level == index,
                            onClick = {
                                touched = true
                                level = index
                            },
                        )
                    }
                }
                Text(levelCaption, color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            SetupSection(title = "Tempo") {
                ChoiceChip("Sem limite", selected = true, onClick = {})
            }
            SetupSection(title = "Profundidade de busca") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        when (engine) {
                            SetupEngine.Stockfish -> "O Stockfish busca até essa profundidade."
                            SetupEngine.Maia -> "A Maia responde com um lance da rede, sem busca."
                            SetupEngine.Lc0 -> "Sem busca nesta aba."
                        },
                        color = Muted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (depthEnabled) depth.toString() else "—",
                        fontWeight = FontWeight.SemiBold,
                        color = if (depthEnabled) Ink else Muted,
                    )
                }
                Slider(
                    value = depth.toFloat(),
                    onValueChange = { depth = it.toInt().coerceIn(1, 20) },
                    valueRange = 1f..20f,
                    steps = 18,
                    enabled = depthEnabled,
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                engine == SetupEngine.Lc0 -> {
                    Text(
                        "O Lc0 daqui só executa os pesos da Maia. Escolha a aba Maia para jogar nesse estilo.",
                        color = Muted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                starting -> {
                    Text("Abrindo a partida…", color = Ink, style = MaterialTheme.typography.bodyLarge)
                }
                !filesReady && engine != SetupEngine.Lc0 -> {
                    Text(
                        prep.message.ifBlank { "Preparando o motor…" },
                        color = if (prep.phase == PrepPhase.Failed) Accent else Ink,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (prep.phase == PrepPhase.Failed && kind != null) {
                        FilledTonalButton(onClick = {
                            val selected = kind
                            scope.launch { facade.prepareEngine(botMatchSettings(selected, rating, depth)) }
                        }) { Text("Tentar de novo") }
                    }
                }
                else -> {
                    Button(
                        onClick = {
                            val selected = kind ?: return@Button
                            scope.launch {
                                starting = true
                                startError = null
                                val userColor = color ?: if (Random.nextBoolean()) PlayerColor.WHITE else PlayerColor.BLACK
                                val ok = facade.startGame(userColor, botMatchSettings(selected, rating, depth))
                                starting = false
                                if (ok) onGameStarted() else startError = facade.prompt.value
                            }
                        },
                        enabled = canStart,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Accent,
                            contentColor = Card,
                            disabledContainerColor = Edge,
                            disabledContentColor = Muted,
                        ),
                    ) {
                        Text("Começar", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    }
                }
            }
            if (startError != null) {
                Text(startError.orEmpty(), color = Accent, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun SetupSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Muted, style = MaterialTheme.typography.labelLarge)
        content()
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val background = when {
        !enabled -> Paper
        selected -> Accent
        else -> Card
    }
    val foreground = when {
        !enabled -> Muted
        selected -> Card
        else -> Ink
    }
    val shape = RoundedCornerShape(20.dp)
    Text(
        label,
        color = foreground,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .clip(shape)
            .border(1.dp, if (selected) Accent else Edge, shape)
            .background(background)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun TopBar(title: String, connected: Boolean, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarIconButton(onClick = onBack) { Chevron(left = true, color = Ink) }
        Text(
            title,
            color = Ink,
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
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
            Text(label, color = Card, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(name, color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            clock,
            color = Ink,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Edge, RoundedCornerShape(8.dp))
                .background(Card)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryPanel(
    tokens: List<app.chesster.chess.AlgebraicToken>,
    shownPly: Int,
    reviewing: Boolean,
    canForward: Boolean,
    onSelect: (Int) -> Unit,
    onForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .border(1.dp, Edge, shape)
            .background(Card)
            .verticalScroll(scroll)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (reviewing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Revendo o lance na tela. O tabuleiro físico não muda.",
                    color = Accent,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onForward, enabled = canForward) {
                    Text("Avançar", color = if (canForward) Accent else Muted)
                }
            }
        }
        if (tokens.isEmpty()) {
            Text("Os lances aparecem aqui.", color = Muted, style = MaterialTheme.typography.bodySmall)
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
                        color = if (token.ply == shownPly) Accent else Ink,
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
private fun CoachRow(
    prompt: String,
    coach: String,
    canReviewBack: Boolean,
    onHint: () -> Unit,
    onReviewBack: () -> Unit,
    onMenu: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(Res.drawable.coach),
                contentDescription = "Treinador",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Ink, RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BarIconButton(onClick = onHint) { Lightbulb(Ink) }
                BarIconButton(onClick = onReviewBack, enabled = canReviewBack) {
                    Chevron(left = true, color = if (canReviewBack) Ink else Muted)
                }
                BarIconButton(onClick = onMenu) { MenuMark(Ink) }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SpeechBubble(prompt.ifBlank { "Quando a partida andar, comento o lance." })
            if (coach.isNotBlank()) SpeechBubble(coach)
        }
    }
}

@Composable
private fun SpeechBubble(text: String) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        text,
        color = Ink,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, Ink, shape)
            .background(Card)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun MatchMenu(
    facade: TrainingFacade,
    playing: Boolean,
    uci: String,
    onUci: (String) -> Unit,
    hintOnBoard: Boolean,
    onToggleHintLeds: (Boolean) -> Unit,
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
        Text("Partida", color = Ink, style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Acender a dica no tabuleiro", color = Ink, modifier = Modifier.weight(1f))
            Switch(checked = hintOnBoard, onCheckedChange = onToggleHintLeds)
        }
        if (playing) {
            FilledTonalButton(onClick = {
                onClose()
                scope.launch { facade.endMatch() }
            }) { Text("Desistir") }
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
            .size(36.dp)
            .clip(CircleShape)
            .border(1.dp, if (enabled) Ink else Edge, CircleShape)
            .background(Card)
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
private fun Lightbulb(color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val s = size.minDimension
        drawCircle(color, radius = s * 0.22f, center = Offset(s / 2f, s * 0.36f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = s * 0.08f))
        drawLine(color, Offset(s / 2f, s * 0.16f), Offset(s / 2f, s * 0.28f), s * 0.08f, StrokeCap.Round)
        drawLine(color, Offset(s * 0.38f, s * 0.70f), Offset(s * 0.62f, s * 0.70f), s * 0.08f, StrokeCap.Round)
        drawLine(color, Offset(s * 0.42f, s * 0.84f), Offset(s * 0.58f, s * 0.84f), s * 0.08f, StrokeCap.Round)
    }
}

@Composable
private fun MenuMark(color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val s = size.minDimension
        val stroke = s * 0.1f
        listOf(0.28f, 0.5f, 0.72f).forEach { y ->
            drawLine(color, Offset(s * 0.18f, s * y), Offset(s * 0.82f, s * y), stroke, StrokeCap.Round)
        }
    }
}

@Composable
private fun BluetoothMark(connected: Boolean) {
    val color = if (connected) Accent else Muted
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

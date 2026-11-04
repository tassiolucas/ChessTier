package app.chesstier.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade
import app.chesstier.badge.BadgeEvent
import app.chesstier.glossary.Glossary
import app.chesstier.board.BoardPhase
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.detectStartingOrientation
import app.chesstier.engine.OPPONENT_ELO_MAX
import app.chesstier.engine.PLAYER_ELO_MAX
import app.chesstier.engine.opponentFor
import app.chesstier.game.GameOutcome
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.launch

@Composable
fun PlayScreen(
    facade: TrainingFacade,
    onConnectBoard: () -> Unit,
    showIntro: Boolean,
    onIntroDismissed: () -> Unit,
    /** "Ver aula" no glossário: leva à aba Aulas (recebe o id da aula relacionada). */
    onOpenLesson: (lessonId: String) -> Unit = {},
) {
    val feed by facade.coachFeed.collectAsState()
    val prompt by facade.prompt.collectAsState()
    val placement by facade.placement.collectAsState()
    val userColor by facade.userColor.collectAsState()
    val highlight by facade.highlight.collectAsState()
    val gameOrientation by facade.orientation.collectAsState()
    val moves by facade.moves.collectAsState()
    val fen by facade.fen.collectAsState()
    val link by facade.link.collectAsState()
    val battery by facade.battery.collectAsState()
    val gameActive by facade.gameActive.collectAsState()
    val gameOver by facade.gameOver.collectAsState()
    val screenMode by facade.screenMode.collectAsState()
    val arrangeMarks by facade.arrangeMarks.collectAsState()
    val speaking by facade.speaking.collectAsState()
    val teaching by facade.teaching.collectAsState()
    val review by facade.review.collectAsState()
    val lastReview by facade.lastReview.collectAsState()
    val orientation = gameOrientation ?: placement?.let(::detectStartingOrientation)
    val scope = rememberCoroutineScope()

    var menuOpen by remember { mutableStateOf(false) }
    var glossaryTerm by remember { mutableStateOf<String?>(null) }
    var badge by remember { mutableStateOf<BadgeEvent?>(null) }
    LaunchedEffect(facade) { facade.badges.collect { badge = it } }

    // Abre Jogar com a última partida (ou a posição inicial, nunca vazio).
    LaunchedEffect(Unit) { facade.restoreLastSession() }

    val game = remember(fen) { fen?.let { runCatching { ChessGame.fromFen(it) }.getOrNull() } }
    val checkSquare = remember(game) {
        game?.takeIf { it.inCheck() }?.let { g ->
            val king = if (g.sideToMove == 'w') 'K' else 'k'
            ('a'..'h').flatMap { f -> (1..8).map { "$f$it" } }.firstOrNull { g.pieceAt(it) == king }
        }
    }

    // Partida na tela: segurar e arrastar, ou tocar na peça e depois no destino.
    val interaction = remember(game, screenMode, gameActive, userColor) {
        val g = game
        val myTurn = g != null && userColor != null &&
            (g.sideToMove == 'w') == (userColor == PlayerColor.WHITE)
        if (!screenMode || !gameActive || g == null || !myTurn) {
            null
        } else {
            val legal = g.legalMoves()
            BoardInteraction(
                canPick = { sq -> legal.any { it.from == sq } },
                targetsFrom = { sq -> legal.filter { it.from == sq }.map { it.to }.toSet() },
                onMove = { from, to ->
                    val move = legal.firstOrNull { it.from == from && it.to == to && (it.promotion == null || it.promotion == 'q') }
                    if (move != null) scope.launch { facade.simulateUci(move.uci()) }
                },
            )
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        val portraitWidth = (maxWidth * 0.40f).coerceAtMost(200.dp)
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(14.dp))
            // Área da coach: retrato + botões à esquerda, até 4 falas à direita.
            // Ocupa todo o espaço acima do tabuleiro, que fica colado embaixo.
            Row(
                Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.width(portraitWidth), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.8f)) {
                        CoachPortrait(Modifier.fillMaxSize())
                        // Alto-falante sutil enquanto a coach fala (aparece e some com fade).
                        val speakerAlpha by animateFloatAsState(if (speaking) 1f else 0f)
                        if (speakerAlpha > 0f) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .alpha(speakerAlpha)
                                    .background(Paper.Light.copy(alpha = 0.8f))
                                    .padding(4.dp),
                            ) {
                                LineIcon(LineIconKind.Speaker, Paper.Rust, size = 18.dp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val btn = (portraitWidth - 12.dp) / 3
                        // Durante o momento de ensino, os controles ficam esmaecidos.
                        val idle = teaching == null
                        SquareIconButton(LineIconKind.Hint, "Dica", { scope.launch { facade.requestHint() } }, size = btn, enabled = idle)
                        SquareIconButton(LineIconKind.Undo, "Voltar lance", { scope.launch { facade.takeBack() } }, size = btn, enabled = idle)
                        SquareIconButton(LineIconKind.Menu, "Menu", { menuOpen = true }, size = btn, enabled = idle)
                    }
                    BoardStatus(
                        connected = link.phase == BoardPhase.Connected,
                        text = when {
                            facade.simulatorOnly -> "Simulador"
                            link.phase == BoardPhase.Connected -> listOfNotNull(
                                link.deviceName ?: "Chessnut Go",
                                battery?.let { "${it.percent}%" },
                            ).joinToString(" · ")
                            gameOver != null -> "Partida encerrada"
                            screenMode -> "Jogando na tela"
                            else -> link.message
                        },
                        onClick = { if (link.phase != BoardPhase.Connected) onConnectBoard() },
                    )
                }
                CoachFeed(feed, Modifier.weight(1f).fillMaxHeight(), onTermClick = { glossaryTerm = it })
            }
            Spacer(Modifier.height(10.dp))
            val rv = review
            if (rv != null) {
                // Revisão: navega pelos lances-chave (somente leitura).
                Text(
                    "Lance-chave ${rv.index + 1} de ${rv.review.moments.size}: ${rv.moment.moveNumber} ${rv.moment.san}",
                    style = MaterialTheme.typography.labelMedium.copy(color = Paper.InkSoft),
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperButton("Anterior", { facade.reviewStep(-1) }, Modifier.weight(1f), enabled = rv.hasPrevious)
                    PaperButton("Próximo", { facade.reviewStep(1) }, Modifier.weight(1f), primary = true, enabled = rv.hasNext)
                    PaperButton("Fechar", { facade.closeReview() }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
            } else if (!gameActive && teaching == null && lastReview?.moments?.isNotEmpty() == true) {
                PaperButton(
                    "Rever com ${LocalCoach.current.withArticle}",
                    { facade.openReview() },
                    Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
            teaching?.let { moment ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((choice, label) in moment.options) {
                        PaperButton(
                            label,
                            { facade.resolveTeaching(choice) },
                            Modifier.weight(1f),
                            primary = choice == app.chesstier.coach.director.TeachingChoice.CONTINUE,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            gameOver?.let { outcome ->
                GameOverBar(outcome, onNewGame = { color -> scope.launch { facade.startGame(color) } })
                Spacer(Modifier.height(10.dp))
            }
            Box(Modifier.fillMaxWidth()) {
                ChessBoardView(
                    placement = rv?.placement?.let { p ->
                        if (orientation == app.chesstier.chess.BoardOrientation.Rotated) app.chesstier.chess.rotatePlacement180(p) else p
                    } ?: placement,
                    userColor = rv?.userColor ?: userColor,
                    orientation = orientation,
                    highlight = if (rv != null) null else highlight,
                    checkSquare = checkSquare,
                    interaction = if (teaching == null && rv == null) interaction else null,
                    arrows = rv?.arrows ?: teaching?.arrows.orEmpty(),
                    arrangeMarks = if (rv == null) arrangeMarks else emptySet(),
                    modifier = Modifier.fillMaxWidth(),
                )
                // Selo de conceito por cima do tabuleiro; não captura toques.
                ConceptBadgeOverlay(
                    event = badge,
                    flip = userColor == PlayerColor.BLACK,
                    modifier = Modifier.matchParentSize(),
                    onFinished = { badge = null },
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    val tierUp by facade.tierUp.collectAsState()
    tierUp?.let { tier ->
        // Comemoração do tier novo no fim da partida.
        PaperDialog(title = "Novo nível!", onDismiss = { facade.dismissTierUp() }) {
            Text(tier.title, style = MaterialTheme.typography.displaySmall.copy(color = Paper.Rust))
            Text(
                "Seus conhecimentos dominados levaram você ao nível ${tier.title}. Veja a árvore em Treinar.",
                style = MaterialTheme.typography.bodyLarge,
            )
            PaperButton("Continuar", { facade.dismissTierUp() }, Modifier.fillMaxWidth(), primary = true)
        }
    }

    glossaryTerm?.let { term ->
        Glossary.find(term)?.let { entry ->
            GlossaryCard(
                entry = entry,
                onDismiss = { glossaryTerm = null },
                onOpenLesson = { glossaryTerm = null; onOpenLesson(it) },
            )
        }
    }
    if (menuOpen) {
        GameMenu(
            facade = facade,
            scope = scope,
            onConnectBoard = onConnectBoard,
            onDismiss = { menuOpen = false },
        )
    }
    if (showIntro) {
        PaperDialog(title = "Primeira partida", onDismiss = onIntroDismissed) {
            Text(
                "${LocalCoach.current.withArticleCap} comenta cada lance enquanto você joga no Chessnut Go.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                "Embaixo do retrato ficam os botões de dica, voltar lance e menu. No menu você escolhe a cor, " +
                    "o nível do oponente e conecta o tabuleiro. As abas embaixo levam ao Início, ao Treino e às Aulas.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("Bom jogo.", style = MaterialTheme.typography.bodyLarge)
            PaperButton("Começar", onIntroDismissed, Modifier.fillMaxWidth(), primary = true)
        }
    }
}

/** Fim de partida à mostra: o resultado e a escolha de cor para a próxima, logo acima do tabuleiro. */
@Composable
private fun GameOverBar(outcome: GameOutcome, onNewGame: (PlayerColor) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            listOfNotNull("Partida encerrada", outcome.result, outcome.reason).joinToString(" · "),
            style = MaterialTheme.typography.titleMedium,
        )
        NewGameButtons("Nova de brancas", "Nova de pretas", onNewGame)
    }
}

/** "De brancas" / "De pretas": a mesma escolha no menu e no fim de partida. */
@Composable
private fun NewGameButtons(
    whiteLabel: String = "De brancas",
    blackLabel: String = "De pretas",
    onNewGame: (PlayerColor) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PaperButton(whiteLabel, { onNewGame(PlayerColor.WHITE) }, Modifier.weight(1f), primary = true)
        PaperButton(blackLabel, { onNewGame(PlayerColor.BLACK) }, Modifier.weight(1f), primary = true)
    }
}

@Composable
private fun BoardStatus(connected: Boolean, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(if (connected) Paper.Sage else Paper.RustSoft)
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium.copy(color = Paper.InkSoft),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.then(
                if (!connected) Modifier.clickable(onClick = onClick) else Modifier,
            ),
        )
    }
}

/** Lista de lances numa linha rolável: "1. e4 e5 2. Nf3 …". */
@Composable
private fun MoveStrip(moves: List<String>) {
    val scroll = rememberScrollState()
    LaunchedEffect(moves.size) { scroll.animateScrollTo(scroll.maxValue) }
    val text = buildString {
        moves.forEachIndexed { i, san ->
            if (i % 2 == 0) append("${i / 2 + 1}. ")
            append(san).append("  ")
        }
    }.ifBlank { " " }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
        Text(text, style = MaterialTheme.typography.labelMedium.copy(color = Paper.Ink), maxLines = 1)
    }
}

@Composable
private fun GameMenu(
    facade: TrainingFacade,
    scope: kotlinx.coroutines.CoroutineScope,
    onConnectBoard: () -> Unit,
    onDismiss: () -> Unit,
) {
    val profile by facade.profile.collectAsState()
    val link by facade.link.collectAsState()
    PaperDialog(title = "Menu", onDismiss = onDismiss) {
        Text("Nova partida", style = MaterialTheme.typography.titleMedium)
        NewGameButtons { color -> onDismiss(); scope.launch { facade.startGame(color) } }
        EloSlider("Seu Elo", profile.estimatedRating, 0, PLAYER_ELO_MAX) {
            scope.launch { facade.setPlayerElo(it) }
        }
        EloSlider("Oponente", profile.engineElo, 0, OPPONENT_ELO_MAX, captionFor = { opponentFor(it).caption }) {
            scope.launch { facade.setOpponentElo(it) }
        }
        Text("Me mostre meus erros na hora", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (mode in app.chesstier.coach.director.TeachMode.entries) {
                PaperButton(
                    mode.label,
                    { scope.launch { facade.setTeachMode(mode) } },
                    Modifier.weight(1f),
                    primary = mode.id == profile.teachMode,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Voz do coach", style = MaterialTheme.typography.titleMedium)
        PaperButton(
            if (profile.voiceMuted) "Voz desligada: ligar" else "Voz ligada: desligar",
            { scope.launch { facade.setMuted(!profile.voiceMuted) } },
            Modifier.fillMaxWidth(),
            primary = !profile.voiceMuted,
        )
        Text("Estilo do tabuleiro", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (st in ChessStyles.all) {
                PaperButton(
                    st.name,
                    { scope.launch { facade.setBoardStyle(st.id) } },
                    Modifier.weight(1f),
                    primary = st.id == profile.boardStyle,
                )
            }
        }
        if (!facade.simulatorOnly) {
            if (link.phase == BoardPhase.Connected) {
                PaperButton("Desconectar tabuleiro", {
                    scope.launch { facade.disconnectBoard() }
                }, Modifier.fillMaxWidth())
            } else {
                PaperButton("Conectar Chessnut Go", { onDismiss(); onConnectBoard() }, Modifier.fillMaxWidth())
                Text("Feche o app oficial do Chessnut: o tabuleiro aceita uma conexão por vez.", style = MaterialTheme.typography.bodySmall)
            }
        }
        PaperButton("Fechar", onDismiss, Modifier.fillMaxWidth())
    }
}

@Composable
private fun EloSlider(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    captionFor: ((Int) -> String)? = null,
    onCommit: (Int) -> Unit,
) {
    var sliding by remember(value) { mutableStateOf(value.toFloat()) }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("${sliding.toInt()}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
        }
        Slider(
            value = sliding,
            onValueChange = { sliding = it },
            onValueChangeFinished = { onCommit(sliding.toInt()) },
            valueRange = min.toFloat()..max.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = Paper.Rust,
                activeTrackColor = Paper.Rust,
                inactiveTrackColor = Paper.Edge,
            ),
        )
        captionFor?.let { Text(it(sliding.toInt()), style = MaterialTheme.typography.bodySmall) }
    }
}

package app.chesstier.ui.lessons.firststeps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.game.PlayerColor
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.firststeps.CaptureOutcome
import app.chesstier.lessons.firststeps.FirstPiece
import app.chesstier.lessons.firststeps.FirstStepsFlow
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.lessons.firststeps.SetupGroup
import app.chesstier.match.MatchPose
import app.chesstier.resources.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import app.chesstier.lessons.firststeps.SetupHint
import kotlin.math.roundToInt
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.reportBoardBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LocalChessStyle
import app.chesstier.ui.flatShadow
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.kit.SpeechBubble
import app.chesstier.ui.kit.TypingSpeechBubble
import app.chesstier.ui.lessons.LessonVoice
import app.chesstier.ui.lessons.LocalLessonVoice
import app.chesstier.ui.lessons.LocalMeasureOnly
import app.chesstier.ui.lessons.ProvideLessonVoice
import app.chesstier.ui.lessons.TutorSays
import app.chesstier.ui.lessons.SegmentBar
import app.chesstier.ui.match.CoachRow
import app.chesstier.ui.match.GameHeader
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Test tag of the lição 1 board (the navigation test taps squares on it). */
internal const val BOARD_TAG = "first-steps-board"
private const val STEPS = 10
private const val TEST_POSITIONS = 3
private const val MANY_MOVES = 99

internal val FirstStepsFlowSaver: Saver<FirstStepsFlow, Any> = Saver(save = { it.saved }, restore = { (it as? String)?.let(FirstStepsFlow::restore) })

/**
 * "Primeiros passos" (#477, #527): holds the flow state; finishing (or passing the test) opens the first lesson.
 * Passing the test goes straight to the lessons through [onTestPassed], with no screen in between.
 */
@Composable
fun FirstStepsScreen(facade: TrainingFacade, onBack: () -> Unit, onNextLesson: () -> Unit, onTestPassed: () -> Unit = onBack) {
    // A font/theme/language change recreates the screen: the step is saved and read back (#609).
    var flow by rememberSaveable(stateSaver = FirstStepsFlowSaver) { mutableStateOf(FirstStepsFlow()) }
    LaunchedEffect(Unit) { facade.prefetchTutorVoice(TutorLessons.SARAH.tutorId) }
    val finished = flow.stage == FirstStepsStage.FINISH || flow.testPassed
    LaunchedEffect(finished) {
        if (!finished) return@LaunchedEffect
        facade.completeFirstSteps()
        if (flow.testPassed) onTestPassed()
    }
    ProvideLessonVoice(facade, TutorLessons.SARAH) { // Primeiros passos é da Sarah, em qualquer andar
        FirstStepsContent(flow, { next -> facade.onStarsCollected(FirstStepsFlow.starsCollected(flow, next)); flow = next }, onBack, onNextLesson)
    }
}

/** Stateless lição 1: the same header, title, step bar, coach line and fixed footer of the lesson match. */
@Composable
fun FirstStepsContent(flow: FirstStepsFlow, onFlowChange: (FirstStepsFlow) -> Unit, onBack: () -> Unit, onNextLesson: () -> Unit) {
    // AC-VOZ-18 (#950): trocar de passo é ação da pessoa e corta a fala que toca na hora; senão a do passo novo (follow) esperava a velha acabar.
    val cut = LocalLessonVoice.current?.cut
    val onFlow: (FirstStepsFlow) -> Unit = { next ->
        if (next.stage != flow.stage || next.pieceIndex != flow.pieceIndex || next.testIndex != flow.testIndex) cut?.invoke()
        onFlowChange(next)
    }
    val plate = stringResource(if (flow.stage == FirstStepsStage.TEST) Res.string.fs_plate_test else Res.string.fs_plate)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.statusBarsPadding()) { GameHeader(plate, onBack) }
        when (flow.stage) {
            FirstStepsStage.INTRO -> IntroStage(flow, onFlow)
            FirstStepsStage.BOARD -> BoardStage(flow, onFlow)
            FirstStepsStage.START_POSITION -> SetupStage(flow, onFlow)
            FirstStepsStage.PIECE, FirstStepsStage.CHALLENGE -> PieceStage(flow, onFlow)
            FirstStepsStage.VALUES -> ValuesStage(flow, onFlow)
            FirstStepsStage.CAPTURE -> CaptureStage(flow, onFlow)
            FirstStepsStage.FINISH -> FinishStage(onBack, onNextLesson)
            FirstStepsStage.TEST -> TestStage(flow, onFlow, onBack, onNextLesson)
        }
    }
}

// ---- frame -----------------------------------------------------------------------------------------------

/** Scrolling body over a fixed footer; a fade at the foot says there is more below (the board must never be cut silently). */
@Composable
private fun FrameShell(footer: @Composable ColumnScope.() -> Unit, body: @Composable ColumnScope.(viewport: Dp) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val scroll = rememberScrollState()
            val viewport = maxHeight
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                body(viewport)
                Box(Modifier.height(BODY_TAIL))
            }
            if (scroll.maxValue != Int.MAX_VALUE && scroll.maxValue - scroll.value > with(LocalDensity.current) { FADE_FROM.toPx() }) {
                val background = ChessTier.colors.background
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(40.dp)
                        .background(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background))),
                    contentAlignment = Alignment.BottomCenter,
                ) { Text("⌄", style = ChessTier.type.characterName.copy(fontSize = 22.sp), color = ChessTier.colors.ink) }
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(ChessTier.colors.ink))
        Column(Modifier.fillMaxWidth().background(ChessTier.colors.background).navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { footer() }
    }
}

private val BODY_TAIL = 8.dp
private val BODY_GAP = 10.dp
private val MIN_BOARD = 240.dp
/** The fade only shows when more than this is hidden below; a smaller rest is the tail and must stay readable. */
private val FADE_FROM = 24.dp

@Composable
private fun Frame(footer: @Composable ColumnScope.() -> Unit, body: @Composable ColumnScope.() -> Unit) =
    FrameShell(footer) { body() }

/** A state copy composed only to be measured: no semantics and no speech (#519, #650). */
@Composable
private fun MeasureOnly(content: @Composable ColumnScope.() -> Unit) =
    androidx.compose.runtime.CompositionLocalProvider(LocalMeasureOnly provides true) {
        Column(Modifier.clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }

/**
 * Screens with the board: [top] (compact header) and [bottom] (the goal) are measured first and the board takes the
 * height that is left in the first view, never wider than the screen. Below [MIN_BOARD] the board takes the full width and the body scrolls.
 */
@Composable
private fun BoardFrame(
    footer: @Composable ColumnScope.() -> Unit,
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
    board: @Composable () -> Unit,
    topStates: List<@Composable ColumnScope.() -> Unit> = emptyList(),
    bottomStates: List<@Composable ColumnScope.() -> Unit> = emptyList(),
) = BoxWithConstraints(Modifier.fillMaxSize()) {
  if (maxWidth > maxHeight) {
    LandscapeBoardFrame(footer, top, bottom, board)
  } else FrameShell(footer) { viewport ->
    // #519: the board is sized from the tallest top and bottom the screen can show (every speech, hint and counter), never from
    // the current one, so it keeps its size and place whatever the state. The other states are measured, never placed.
    Layout(
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = top)
            Box { board() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = bottom)
            (topStates + bottomStates).forEach { MeasureOnly(it) }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val free = Constraints(minWidth = width, maxWidth = width)
        val head = measurables[0].measure(free)
        val foot = measurables[2].measure(free)
        val extra = measurables.drop(3).map { it.measure(free) }
        val headRoom = maxOf(head.height, extra.take(topStates.size).maxOfOrNull { it.height } ?: 0)
        val footRoom = maxOf(foot.height, extra.drop(topStates.size).maxOfOrNull { it.height } ?: 0)
        val gap = BODY_GAP.roundToPx()
        val left = viewport.roundToPx() - BODY_TAIL.roundToPx() - gap - headRoom - footRoom - 2 * gap
        // Too little height for a usable board: take the full width like the design and let the body scroll (⌄ says so).
        val side = if (left >= MIN_BOARD.roundToPx()) left.coerceAtMost(width) else width
        val grid = measurables[1].measure(Constraints.fixed(side, side))
        layout(width, headRoom + gap + side + gap + footRoom) {
            head.place(0, 0)
            grid.place((width - side) / 2, headRoom + gap)
            foot.place(0, headRoom + gap + side + gap)
        }
    }
  }
}

/** Landscape (#570): the board is the square of the screen height on the left; the texts scroll beside it over the fixed footer. */
@Composable
private fun LandscapeBoardFrame(
    footer: @Composable ColumnScope.() -> Unit,
    top: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
    board: @Composable () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
    val side = minOf(maxHeight, maxWidth * 0.58f)
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(side)) { board() }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { top(); bottom(); Box(Modifier.height(BODY_TAIL)) } // tail: the last label never touches the divider (#570)
            Box(Modifier.fillMaxWidth().height(2.dp).background(ChessTier.colors.ink))
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { footer() }
        }
    }
}

@Composable
private fun Title(text: String, size: Int = 28) = Text(text, style = ChessTier.type.characterName.copy(fontSize = size.sp), color = ChessTier.colors.ink)

@Composable
private fun Subtitle(text: String) = Text(text, style = ChessTier.type.speech, color = ChessTier.colors.support)

@Composable
private fun Steps(step: Int, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SegmentBar(step, count = STEPS)
        Text(label, style = ChessTier.type.plate, color = ChessTier.colors.support)
    }
}

/** A fala da Sarah na lição (#612): o balão e a voz são do [TutorSays], compartilhado com as demais telas de lição (#623). */
@Composable
private fun Sarah(text: String) = TutorSays(text)

/** Compact header of the board screens: title and step label on one line, then the step bar. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun HeadLine(title: String, label: String?) {
    FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Title(title, size = 22)
        if (label != null) Text(label, style = ChessTier.type.plate, color = ChessTier.colors.support)
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, strong: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val colors = ChessTier.colors
    val shadow = if (strong) Modifier.flatShadow(colors.ink, 3.dp) else Modifier
    Column(modifier.fillMaxWidth().then(shadow).background(colors.bubble).hairline(colors.ink, if (strong) 3.dp else 2.dp).padding(12.dp), content = content)
}

@Composable
private fun SectionLabel(text: String) = Text(text, style = ChessTier.type.plate, color = ChessTier.colors.ink)

/**
 * The one board of every stage: the same [ChessBoardView] as the match, so pieces drag-and-drop or tap-then-tap with the
 * same lift, return spring and slide. [onEmptyTap] answers taps on the plain boards (naming a square, placing a tray piece).
 */
@Composable
private fun Board(flow: FirstStepsFlow, onFlow: (FirstStepsFlow) -> Unit, onEmptyTap: ((String) -> Unit)? = null, modifier: Modifier = Modifier) {
    val interaction = when (flow.stage) {
        FirstStepsStage.CAPTURE, FirstStepsStage.TEST -> {
            val puzzle = flow.puzzle
            remember(flow) {
                BoardInteraction(
                    canPick = { flow.outcome != CaptureOutcome.RIGHT && puzzle.canPick(it) },
                    targetsFrom = puzzle::legalTargets,
                    onMove = { from, to -> onFlow(flow.capture(from, to)) },
                )
            }
        }
        FirstStepsStage.PIECE, FirstStepsStage.CHALLENGE -> {
            val run = flow.run
            remember(flow) {
                BoardInteraction(
                    canPick = { run != null && it == run.at },
                    targetsFrom = { from -> if (run != null && from == run.at) run.reach else emptySet() },
                    onMove = { _, to -> onFlow(flow.tapSquare(to)) },
                ).also { it.onMiss = { to -> onFlow(flow.missSquare(to)) } }
            }
        }
        else -> null
    }
    val tapSquare: ((String) -> Unit)? = when (flow.stage) {
        FirstStepsStage.BOARD -> { sq -> onFlow(flow.nameSquare(sq)) }
        FirstStepsStage.START_POSITION -> onEmptyTap
        else -> null
    }
    ChessBoardView(
        placement = flow.placement,
        userColor = PlayerColor.WHITE,
        orientation = null,
        highlight = null,
        modifier = Modifier.fillMaxWidth().testTag(BOARD_TAG).reportBoardBounds().then(modifier),
        interaction = interaction,
        onSquareTap = tapSquare,
        marks = firstStepsMarks(flow),
    )
}

// ---- stages ----------------------------------------------------------------------------------------------

@Composable
private fun IntroStage(flow: FirstStepsFlow, onFlow: (FirstStepsFlow) -> Unit) = Frame(
    footer = {
        DsButton(stringResource(Res.string.fs_start_from_zero), { onFlow(flow.start()) }, Modifier.fillMaxWidth(), primary = true)
        DsButton(stringResource(Res.string.fs_already_play), { onFlow(flow.startTest()) }, Modifier.fillMaxWidth())
    },
) {
    Title(stringResource(Res.string.fs_intro_title))
    // AC-TUT-12: uma fala só (ensina do zero, quem já sabe pode pular), sem se apresentar de novo. Ainda sem clipe gravado: só texto, nunca TTS (docs/voz/lote6-pendentes.md).
    TutorSays(stringResource(Res.string.fs_intro_zero_text), speak = false)
    Card(strong = true) {
        SectionLabel(stringResource(Res.string.fs_intro_see))
        listOf(Res.string.fs_intro_1, Res.string.fs_intro_2, Res.string.fs_intro_3, Res.string.fs_intro_4).forEachIndexed { i, item ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(24.dp).background(ChessTier.colors.ink), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", style = ChessTier.type.plate, color = ChessTier.colors.background)
                }
                Text(stringResource(item), style = ChessTier.type.speech, color = ChessTier.colors.ink)
            }
        }
    }
    Subtitle(stringResource(Res.string.fs_intro_time))
    Text(stringResource(Res.string.fs_intro_skip_title), style = ChessTier.type.speech.copy(fontWeight = FontWeight.SemiBold), color = ChessTier.colors.ink)
    Subtitle(stringResource(Res.string.fs_intro_skip_body))
}

@Composable
private fun BoardStage(flow: FirstStepsFlow, onFlow: (FirstStepsFlow) -> Unit) = BoardFrame(
    footer = { DsButton(stringResource(Res.string.fs_continue), { onFlow(flow.next()) }, Modifier.fillMaxWidth(), primary = true) },
    top = {
        HeadLine(stringResource(Res.string.fs_board_title), stringResource(Res.string.fs_step, flow.step))
        SegmentBar(flow.step, count = STEPS)
        Sarah(stringResource(Res.string.fs_board_speech))
    },
    bottom = {
        Text(stringResource(Res.string.fs_board_legend), style = ChessTier.type.plate, color = ChessTier.colors.support)
        Card(strong = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(flow.boardSquare, style = ChessTier.type.characterName.copy(fontSize = 32.sp), color = ChessTier.colors.ink)
                Text(
                    stringResource(Res.string.fs_board_card, flow.boardSquare[0].toString(), flow.boardSquare[1].toString()),
                    style = ChessTier.type.speech, color = ChessTier.colors.ink,
                )
            }
        }
    },
    board = { Board(flow, onFlow) },
)

private val setupSpeech: List<StringResource> = listOf(
    Res.string.fs_setup_speech_0, Res.string.fs_setup_speech_1, Res.string.fs_setup_speech_2,
    Res.string.fs_setup_speech_3, Res.string.fs_setup_speech_4, Res.string.fs_setup_speech_5,
)

private fun SetupHint.res(): StringResource = when (this) {
    SetupHint.PAWN -> Res.string.fs_setup_hint_pawn
    SetupHint.ROOK -> Res.string.fs_setup_hint_rook
    SetupHint.KNIGHT -> Res.string.fs_setup_hint_knight
    SetupHint.BISHOP -> Res.string.fs_setup_hint_bishop
    SetupHint.QUEEN -> Res.string.fs_setup_hint_queen
    SetupHint.KING -> Res.string.fs_setup_hint_king
    SetupHint.SIDE -> Res.string.fs_setup_hint_side
}

/** Test tag of the tray stack holding [letter] (FEN letter: upper case white, lower case black). */
internal fun trayTag(letter: Char) = "first-steps-tray-$letter"

/** A tray piece being held: where the finger is, in root coordinates. */
private data class TrayHold(val letter: Char, val pos: Offset, val moved: Boolean = false)

/**
 * "A posição inicial" (#527): an empty board with outlined target squares and the pieces of the step in a tray below.
 * Drag a piece onto its square, or tap it and then the square; a wrong square sends it back with the teacher's hint,
 * and the step only moves on once the whole group is in place.
 */
@Composable
private fun SetupStage(flow: FirstStepsFlow, onFlow: (FirstStepsFlow) -> Unit) {
    val current by rememberUpdatedState(flow)
    var picked by remember { mutableStateOf<Char?>(null) }
    var hold by remember { mutableStateOf<TrayHold?>(null) }
    var boardRect by remember { mutableStateOf(Rect.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val selected = picked?.takeIf { it in flow.tray }

    fun squareAt(p: Offset): String? {
        if (!boardRect.contains(p)) return null
        val cell = boardRect.width / 8f
        val col = ((p.x - boardRect.left) / cell).toInt().coerceIn(0, 7)
        val row = ((p.y - boardRect.top) / cell).toInt().coerceIn(0, 7)
        return "${'a' + col}${8 - row}"
    }
    fun drop(letter: Char, square: String) {
        picked = null
        onFlow(current.dropPiece(letter, square))
    }

    val speech = flow.setupHint?.res() ?: setupSpeech[flow.placed]
    val speeches = setupSpeech + SetupHint.entries.map { it.res() }
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        BoardFrame(
            footer = {
                if (flow.canContinue) DsButton(stringResource(Res.string.fs_continue), { onFlow(flow.next()) }, Modifier.fillMaxWidth(), primary = true)
                else ChessButton(stringResource(Res.string.fs_setup_locked), ButtonKind.Locked, {}, Modifier.fillMaxWidth())
            },
            top = setupTop(flow, speech),
            topStates = speeches.map { setupTop(flow, it) },
            board = {
                Board(flow, onFlow, onEmptyTap = { sq -> selected?.let { drop(it, sq) } }, modifier = Modifier.onGloballyPositioned { boardRect = it.boundsInRoot() })
            },
            bottom = {
                SetupTray(
                    flow.tray, selected, hold?.letter,
                    onHold = { letter, pos -> hold = TrayHold(letter, pos) },
                    onMove = { pos -> hold = hold?.copy(pos = pos, moved = true) },
                    onRelease = { letter, moved ->
                        val last = hold
                        hold = null
                        if (!moved) picked = if (picked == letter) null else letter
                        else last?.let { h -> squareAt(h.pos)?.let { drop(letter, it) } }
                    },
                )
            },
        )
        hold?.takeIf { it.moved }?.let { h ->
            val size = boardRect.width / 8f * 1.4f
            Box(Modifier.offset { IntOffset((h.pos.x - origin.x - size / 2).roundToInt(), (h.pos.y - origin.y - size * 1.1f).roundToInt()) }) {
                LetterIcon(h.letter, with(LocalDensity.current) { size.toDp() })
            }
        }
    }
}

private fun setupTop(flow: FirstStepsFlow, speech: StringResource): @Composable ColumnScope.() -> Unit = {
    HeadLine(stringResource(Res.string.fs_setup_title), stringResource(Res.string.fs_step, flow.step))
    SegmentBar(flow.step, count = STEPS)
    Sarah(stringResource(speech))
}

/** The pieces of the step, one slot per kind with a count badge; empty once the group is placed. */
@Composable
private fun SetupTray(
    tray: Map<Char, Int>, selected: Char?, held: Char?,
    onHold: (Char, Offset) -> Unit, onMove: (Offset) -> Unit, onRelease: (Char, Boolean) -> Unit,
) {
    val colors = ChessTier.colors
    Row(Modifier.fillMaxWidth().height(TRAY_HEIGHT), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        tray.forEach { (letter, count) ->
            var root by remember { mutableStateOf(Offset.Zero) }
            val on = letter == selected || letter == held
            Box(
                Modifier.size(TRAY_HEIGHT).background(colors.bubble).hairline(colors.ink, if (on) 3.dp else 1.dp)
                    .testTag(trayTag(letter))
                    .onGloballyPositioned { root = it.positionInRoot() }
                    .pointerInput(letter) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            onHold(letter, root + down.position)
                            var moved = false
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                                if (moved || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    moved = true
                                    onMove(root + change.position)
                                }
                            }
                            onRelease(letter, moved)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                LetterIcon(letter, TRAY_HEIGHT - 12.dp)
                if (count > 1) {
                    Text(
                        "×$count", Modifier.align(Alignment.BottomEnd).background(colors.ink).padding(horizontal = 4.dp),
                        style = ChessTier.type.plate.copy(fontSize = 11.sp), color = colors.background,
                    )
                }
            }
        }
    }
}

private val TRAY_HEIGHT = 56.dp

/** A piece of either colour (FEN letter) drawn with the player's chosen set. */
@Composable
private fun LetterIcon(letter: Char, size: androidx.compose.ui.unit.Dp) {
    val set = LocalChessStyle.current.pieces
    Canvas(Modifier.size(size)) { set.draw(this, letter, Rect(androidx.compose.ui.geometry.Offset.Zero, Size(this.size.width, this.size.height))) }
}

private fun FirstPiece.nameRes(): StringResource = when (this) {
    FirstPiece.ROOK -> Res.string.fs_piece_rook
    FirstPiece.BISHOP -> Res.string.fs_piece_bishop
    FirstPiece.QUEEN -> Res.string.fs_piece_queen
    FirstPiece.KNIGHT -> Res.string.fs_piece_knight
    FirstPiece.KING -> Res.string.fs_piece_king
    FirstPiece.PAWN -> Res.string.fs_piece_pawn
}

private fun FirstPiece.aRes(): StringResource = when (this) {
    FirstPiece.ROOK -> Res.string.fs_a_rook
    FirstPiece.BISHOP -> Res.string.fs_a_bishop
    FirstPiece.QUEEN -> Res.string.fs_a_queen
    FirstPiece.KNIGHT -> Res.string.fs_a_knight
    FirstPiece.KING -> Res.string.fs_a_king
    FirstPiece.PAWN -> Res.string.fs_a_pawn
}

private fun FirstPiece.speechRes(): StringResource = when (this) {
    FirstPiece.ROOK -> Res.string.fs_speech_rook
    FirstPiece.BISHOP -> Res.string.fs_speech_bishop
    FirstPiece.QUEEN -> Res.string.fs_speech_queen
    FirstPiece.KNIGHT -> Res.string.fs_speech_knight
    FirstPiece.KING -> Res.string.fs_speech_king
    FirstPiece.PAWN -> Res.string.fs_speech_pawn
}

private fun FirstPiece.challengeTitleRes(): StringResource = when (this) {
    FirstPiece.ROOK -> Res.string.fs_challenge_title_rook
    FirstPiece.BISHOP -> Res.string.fs_challenge_title_bishop
    FirstPiece.QUEEN -> Res.string.fs_challenge_title_queen
    FirstPiece.KNIGHT -> Res.string.fs_challenge_title_knight
    FirstPiece.KING -> Res.string.fs_challenge_title_king
    FirstPiece.PAWN -> Res.string.fs_challenge_title_pawn
}

/** Sarah's own lines for each piece's challenge (AC-AUL-44): opening, hint, done and miss, never shared between pieces. */
private fun FirstPiece.challengeOpenRes(): StringResource = when (this) {
    FirstPiece.ROOK -> Res.string.fs_challenge_line_open_rook
    FirstPiece.BISHOP -> Res.string.fs_challenge_line_open_bishop
    FirstPiece.QUEEN -> Res.string.fs_challenge_line_open_queen
    FirstPiece.KNIGHT -> Res.string.fs_challenge_line_open_knight
    FirstPiece.KING -> Res.string.fs_challenge_line_open_king
    FirstPiece.PAWN -> Res.string.fs_challenge_line_open_pawn
}

private fun FirstPiece.challengeHintRes(): StringResource = when (this) {
    FirstPiece.ROOK -> Res.string.fs_challenge_line_hint_rook
    FirstPiece.BISHOP -> Res.string.fs_challenge_line_hint_bishop
    FirstPiece.QUEEN -> Res.string.fs_challenge_line_hint_queen
    FirstPiece.KNIGHT -> Res.string.fs_challenge_line_hint_knight
    FirstPiece.KING -> Res.string.fs_challenge_line_hint_king
    FirstPiece.PAWN -> Res.string.fs_challenge_line_hint_pawn
}

/** Two variants of "done", picked by the moves it took; two of "miss", alternating with each miss. */
private fun FirstPiece.challengeDoneRes(variant: Int): StringResource = if (variant % 2 == 0) when (this) {
    FirstPiece.ROOK -> Res.string.fs_challenge_line_done_rook_1
    FirstPiece.BISHOP -> Res.string.fs_challenge_line_done_bishop_1
    FirstPiece.QUEEN -> Res.string.fs_challenge_line_done_queen_1
    FirstPiece.KNIGHT -> Res.string.fs_challenge_line_done_knight_1
    FirstPiece.KING -> Res.string.fs_challenge_line_done_king_1
    FirstPiece.PAWN -> Res.string.fs_challenge_line_done_pawn_1
} else when (this) {
    FirstPiece.ROOK -> Res.string.fs_challenge_line_done_rook_2
    FirstPiece.BISHOP -> Res.string.fs_challenge_line_done_bishop_2
    FirstPiece.QUEEN -> Res.string.fs_challenge_line_done_queen_2
    FirstPiece.KNIGHT -> Res.string.fs_challenge_line_done_knight_2
    FirstPiece.KING -> Res.string.fs_challenge_line_done_king_2
    FirstPiece.PAWN -> Res.string.fs_challenge_line_done_pawn_2
}

private fun FirstPiece.challengeMissRes(variant: Int): StringResource = if (variant % 2 == 1) when (this) {
    FirstPiece.ROOK -> Res.string.fs_challenge_line_miss_rook_1
    FirstPiece.BISHOP -> Res.string.fs_challenge_line_miss_bishop_1
    FirstPiece.QUEEN -> Res.string.fs_challenge_line_miss_queen_1
    FirstPiece.KNIGHT -> Res.string.fs_challenge_line_miss_knight_1
    FirstPiece.KING -> Res.string.fs_challenge_line_miss_king_1
    FirstPiece.PAWN -> Res.string.fs_challenge_line_miss_pawn_1
} else when (this) {
    FirstPiece.ROOK -> Res.string.fs_challenge_line_miss_rook_2
    FirstPiece.BISHOP -> Res.string.fs_challenge_line_miss_bishop_2
    FirstPiece.QUEEN -> Res.string.fs_challenge_line_miss_queen_2
    FirstPiece.KNIGHT -> Res.string.fs_challenge_line_miss_knight_2
    FirstPiece.KING -> Res.string.fs_challenge_line_miss_king_2
    FirstPiece.PAWN -> Res.string.fs_challenge_line_miss_pawn_2
}

/** A piece drawn with the player's chosen set (white). */
@Composable
private fun PieceIcon(piece: FirstPiece, size: androidx.compose.ui.unit.Dp) {
    val set = LocalChessStyle.current.pieces
    Canvas(Modifier.size(size)) { set.draw(this, piece.symbol, Rect(androidx.compose.ui.geometry.Offset.Zero, Size(this.size.width, this.size.height))) }
}

@Composable
private fun PieceStage(flow: FirstStepsFlow, onFlow: (FirstStepsFlow) -> Unit) {
    val run = checkNotNull(flow.run)
    val challenge = flow.stage == FirstStepsStage.CHALLENGE
    val speech = when {
        !challenge -> flow.piece.speechRes()
        run.done -> flow.piece.challengeDoneRes(run.moves)
        flow.challengeHint -> flow.piece.challengeHintRes()
        flow.challengeMisses > 0 -> flow.piece.challengeMissRes(flow.challengeMisses)
        else -> flow.piece.challengeOpenRes()
    }
    // every speech this screen can show (#519): the board is sized for the longest
    val speeches = if (challenge) with(flow.piece) {
        listOf(challengeOpenRes(), challengeHintRes(), challengeDoneRes(0), challengeDoneRes(1), challengeMissRes(1), challengeMissRes(2))
    } else FirstPiece.entries.map { it.speechRes() }
    BoardFrame(
        footer = {
            if (!challenge) {
                DsButton(stringResource(Res.string.fs_go_challenge), { onFlow(flow.next()) }, Modifier.fillMaxWidth(), primary = true)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DsButton(stringResource(Res.string.fs_hint), { onFlow(flow.showChallengeHint()) }, Modifier.weight(1f))
                    DsButton(stringResource(Res.string.fs_restart), { onFlow(flow.restartChallenge()) }, Modifier.weight(1f))
                }
                if (flow.canContinue) DsButton(stringResource(Res.string.fs_continue), { onFlow(flow.next()) }, Modifier.fillMaxWidth(), primary = true)
                else ChessButton(stringResource(Res.string.fs_take_stars, run.total), ButtonKind.Locked, {}, Modifier.fillMaxWidth())
            }
        },
        top = pieceTop(flow, challenge, speech),
        topStates = speeches.map { pieceTop(flow, challenge, it) },
        board = { Board(flow, onFlow) },
        bottom = {
            if (!challenge) Subtitle(stringResource(Res.string.fs_piece_instruction, run.total))
            Text(
                if (challenge) {
                    if (run.moves == 1) stringResource(Res.string.fs_stars_moves_one, run.collected, run.total)
                    else stringResource(Res.string.fs_stars_moves_many, run.collected, run.total, run.moves)
                } else stringResource(Res.string.fs_stars_count, run.collected, run.total),
                style = ChessTier.type.speech.copy(fontWeight = FontWeight.SemiBold), color = ChessTier.colors.ink,
            )
        },
        bottomStates = if (challenge) listOf({ Text(stringResource(Res.string.fs_stars_moves_many, run.collected, run.total, MANY_MOVES), style = ChessTier.type.speech.copy(fontWeight = FontWeight.SemiBold), color = ChessTier.colors.ink) }) else emptyList(),
    )
}

private fun pieceTop(flow: FirstStepsFlow, challenge: Boolean, speech: StringResource): @Composable ColumnScope.() -> Unit = {
    val stepLabel = stringResource(if (challenge) Res.string.fs_step_challenge else Res.string.fs_step, flow.step)
    if (challenge) HeadLine(stringResource(flow.piece.challengeTitleRes()), stepLabel)
    else {
        PieceRow(flow.piece)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stepLabel, style = ChessTier.type.plate, color = ChessTier.colors.support)
            Text(
                stringResource(Res.string.fs_piece_counter, stringResource(flow.piece.nameRes()).uppercase(), flow.pieceIndex + 1),
                style = ChessTier.type.plate, color = ChessTier.colors.support,
            )
        }
    }
    SegmentBar(flow.step, count = STEPS)
    Sarah(stringResource(speech))
}

@Composable
private fun PieceRow(current: FirstPiece) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FirstPiece.entries.forEach { piece ->
            val on = piece == current
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().background(ChessTier.colors.bubble).hairline(ChessTier.colors.ink, if (on) 3.dp else 1.dp).padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) { PieceIcon(piece, 28.dp) }
                Text(stringResource(piece.nameRes()), style = ChessTier.type.plate.copy(fontSize = 10.sp), color = ChessTier.colors.ink, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ValuesStage(flow: FirstStepsFlow, onFlow: (FirstStepsFlow) -> Unit) = Frame(
    footer = { DsButton(stringResource(Res.string.fs_continue), { onFlow(flow.next()) }, Modifier.fillMaxWidth(), primary = true) },
) {
    Title(stringResource(Res.string.fs_values_title))
    Steps(flow.step, stringResource(Res.string.fs_step, flow.step))
    Sarah(stringResource(Res.string.fs_values_speech))
    val order = listOf(FirstPiece.PAWN, FirstPiece.KNIGHT, FirstPiece.BISHOP, FirstPiece.ROOK, FirstPiece.QUEEN, FirstPiece.KING)
    order.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { piece -> ValueCard(piece, piece in flow.compared, Modifier.weight(1f)) { onFlow(flow.compare(piece)) } }
        }
    }
    CompareCard(flow.compared)
}

@Composable
private fun ValueCard(piece: FirstPiece, picked: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val colors = ChessTier.colors
    Row(
        modifier.then(if (picked) Modifier.flatShadow(colors.ink, 3.dp) else Modifier).background(colors.bubble)
            .hairline(colors.ink, if (picked) 3.dp else 1.dp).clickable(onClick = onTap).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PieceIcon(piece, 36.dp)
        Column {
            Text(stringResource(piece.nameRes()), style = ChessTier.type.plate, color = colors.ink)
            val points = piece.points
            Text(points?.toString() ?: stringResource(Res.string.fs_value_king), style = ChessTier.type.characterName.copy(fontSize = 24.sp), color = colors.ink)
            Text(
                stringResource(if (points == null) Res.string.fs_value_king_unit else if (points == 1) Res.string.fs_value_point else Res.string.fs_value_points),
                style = ChessTier.type.plate.copy(fontSize = 10.sp), color = colors.support,
            )
        }
    }
}

@Composable
private fun CompareCard(compared: List<FirstPiece>) {
    Card(strong = true) {
        SectionLabel(stringResource(Res.string.fs_compare_title))
        if (compared.size < 2) {
            Subtitle(stringResource(Res.string.fs_compare_none))
            return@Card
        }
        val (high, low) = compared.sortedByDescending { it.points ?: Int.MAX_VALUE }
        val sign = when { (high.points ?: Int.MAX_VALUE) == (low.points ?: Int.MAX_VALUE) -> "=" else -> ">" }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            PieceIcon(high, 32.dp)
            Text("${high.points ?: "∞"}  $sign  ${low.points ?: "∞"}", style = ChessTier.type.characterName.copy(fontSize = 24.sp), color = ChessTier.colors.ink)
            PieceIcon(low, 32.dp)
        }
        val text = when {
            high == FirstPiece.KING -> stringResource(Res.string.fs_compare_king)
            sign == "=" -> stringResource(Res.string.fs_compare_even)
            else -> stringResource(Res.string.fs_compare_win, stringResource(high.aRes()), stringResource(low.aRes()), high.points!! - low.points!!)
        }
        Subtitle(text)
    }
}

@Composable
private fun CaptureStage(flow: FirstStepsFlow, onFlow: (FirstStepsFlow) -> Unit) = BoardFrame(
    footer = {
        when {
            flow.canContinue -> DsButton(stringResource(Res.string.fs_continue), { onFlow(flow.next()) }, Modifier.fillMaxWidth(), primary = true)
            flow.hintsLeft -> DsButton(stringResource(if (flow.hints == 0) Res.string.fs_hint else Res.string.fs_capture_other_hint), { onFlow(flow.hint()) }, Modifier.fillMaxWidth())
            else -> ChessButton(stringResource(Res.string.fs_capture_no_hints), ButtonKind.Locked, {}, Modifier.fillMaxWidth())
        }
    },
    top = captureTop(flow, when {
        flow.outcome == CaptureOutcome.RIGHT -> Res.string.fs_capture_right
        flow.outcome == CaptureOutcome.WRONG -> Res.string.fs_capture_wrong
        flow.hints == 2 -> Res.string.fs_capture_speech_2
        else -> Res.string.fs_capture_speech_0
    }),
    topStates = listOf(Res.string.fs_capture_right, Res.string.fs_capture_wrong, Res.string.fs_capture_speech_2, Res.string.fs_capture_speech_0).map { captureTop(flow, it) },
    bottomStates = listOf(1, 2).map { hints -> { CaptureHint(hints) } },
    board = { Board(flow, onFlow) },
    bottom = {
        if (flow.hints >= 1) CaptureHint(flow.hints)
    },
)

private fun captureTop(flow: FirstStepsFlow, speech: StringResource): @Composable ColumnScope.() -> Unit = {
    HeadLine(stringResource(Res.string.fs_capture_title), stringResource(Res.string.fs_step, flow.step))
    SegmentBar(flow.step, count = STEPS)
    Subtitle(stringResource(Res.string.fs_capture_subtitle))
    Sarah(stringResource(speech))
}

@Composable
private fun CaptureHint(hints: Int) = Card(strong = true) {
    SectionLabel(stringResource(if (hints == 1) Res.string.fs_capture_hint_1 else Res.string.fs_capture_hint_2))
    Text(
        stringResource(if (hints == 1) Res.string.fs_capture_hint_1_body else Res.string.fs_capture_hint_2_body),
        style = ChessTier.type.speech, color = ChessTier.colors.ink,
    )
}

@Composable
private fun FinishStage(onBack: () -> Unit, onNextLesson: () -> Unit) = Frame(
    footer = {
        DsButton(stringResource(Res.string.fs_go_lesson_2), onNextLesson, Modifier.fillMaxWidth(), primary = true)
        DsButton(stringResource(Res.string.fs_back_to_lessons), onBack, Modifier.fillMaxWidth())
    },
) {
    Title(stringResource(Res.string.fs_done_title))
    // AC-AUL-42 (#933): Sarah appears once, in the coach row below; no big photo of her here.
    Sarah(stringResource(Res.string.fs_done_speech))
    Card(strong = true) {
        SectionLabel(stringResource(Res.string.fs_done_learned))
        listOf(Res.string.fs_intro_1, Res.string.fs_done_pieces, Res.string.fs_intro_3, Res.string.fs_intro_4).forEach {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(20.dp).background(ChessTier.colors.ink), contentAlignment = Alignment.Center) {
                    Text("✓", style = ChessTier.type.plate, color = ChessTier.colors.background)
                }
                Text(stringResource(it), style = ChessTier.type.speech, color = ChessTier.colors.ink)
            }
        }
    }
    Subtitle(stringResource(Res.string.fs_done_next))
}

@Composable
private fun TestStage(flow: FirstStepsFlow, onFlow: (FirstStepsFlow) -> Unit, onBack: () -> Unit, onNextLesson: () -> Unit) {
    if (flow.testPassed) return Box(Modifier.fillMaxSize()) // the lessons list takes over (onTestPassed)
    if (flow.testFailed) return Frame(
        footer = { DsButton(stringResource(Res.string.fs_start_from_zero), { onFlow(flow.restartFromBoard()) }, Modifier.fillMaxWidth(), primary = true) },
    ) {
        Title(stringResource(Res.string.fs_test_wrong_title))
        Sarah(stringResource(Res.string.fs_test_wrong_speech))
    }
    BoardFrame(
        footer = { DsButton(stringResource(Res.string.fs_back_to_lessons), onBack, Modifier.fillMaxWidth()) },
        top = {
            HeadLine(stringResource(Res.string.fs_test_title, flow.testIndex + 1), null)
            SegmentBar(flow.testIndex, count = TEST_POSITIONS)
            Subtitle(stringResource(Res.string.fs_test_subtitle))
        },
        board = { Board(flow, onFlow) },
        bottom = {
            Card {
                Text(stringResource(Res.string.fs_test_no_hints), style = ChessTier.type.speech.copy(fontWeight = FontWeight.SemiBold), color = ChessTier.colors.ink)
                Subtitle(stringResource(Res.string.fs_test_rule))
            }
        },
    )
}

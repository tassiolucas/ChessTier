package app.chesstier.academy.openings

import app.chesstier.ui.BoardColumn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import org.jetbrains.compose.resources.StringResource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import app.chesstier.ui.LocalReduceMotion
import androidx.compose.ui.draw.rotate
import app.chesstier.academy.TutorBands
import app.chesstier.academy.LocalJourney
import app.chesstier.academy.TutorBand
import app.chesstier.academy.eloSpanText
import app.chesstier.academy.tutorBandLabel
import app.chesstier.journey.Roster
import app.chesstier.ui.NightColors
import app.chesstier.ui.badge.InsigniaImages
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.map.insigniaColor
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import app.chesstier.ui.flatShadow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import app.chesstier.ui.kit.MIN_TOUCH_TARGET
import app.chesstier.ui.kit.NotationText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.chesstier.MoveHighlight
import app.chesstier.chess.ChessGame
import app.chesstier.chess.NotationFocus
import app.chesstier.chess.NotationTarget
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.chess.BoardOrientation
import app.chesstier.resources.*
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.kit.DsButton
import org.jetbrains.compose.resources.stringResource

/** Square paper card of the Academia boards: ink hairline, no rounding. */
@Composable
private fun InkBox(modifier: Modifier = Modifier, fill: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = ChessTier.colors
    Column(
        modifier.fillMaxWidth()
            .background(if (fill) c.ink else c.bubble)
            .border(BorderStroke(1.5.dp, c.ink))
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun Caption(text: String) =
    Text(text, style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support, letterSpacing = 1.2.sp))


@Composable
private fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) =
    ChipBox(selected, modifier, onClick) { ink ->
        Text(label, style = MaterialTheme.typography.labelLarge.copy(color = ink, fontWeight = FontWeight.Bold))
    }

@Composable
private fun ChipBox(selected: Boolean, modifier: Modifier, onClick: () -> Unit, content: @Composable ColumnScope.(Color) -> Unit) {
    val c = ChessTier.colors
    Column(
        modifier.defaultMinSize(minHeight = MIN_TOUCH_TARGET)
            .background(if (selected) c.ink else c.bubble)
            .border(BorderStroke(1.5.dp, c.ink))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        // The label sits in the middle of the chip, never glued to its top edge (#570).
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content(if (selected) c.bubble else c.ink) }
}

/** Band chip: the tutor's insignia once beaten (else a locked/empty diamond), and the Elo range (no tutor name, AC-ACA-04). */
@Composable
private fun BandChip(band: TutorBand, selected: Boolean, onClick: () -> Unit) {
    val journey = LocalJourney.current
    val opponent = Roster.forFloor(band.floor)
    val badge = when {
        opponent != null && band.floor in TutorBands.wonFloors(journey) ->
            BadgeState.Earned(insigniaColor(opponent, ChessTier.colors === NightColors), InsigniaImages.small(opponent.id))
        band.floor in TutorBands.unlockedFloors(journey) -> BadgeState.InPlay
        else -> BadgeState.Locked
    }
    ChipBox(selected, Modifier.widthIn(min = 96.dp), onClick) { ink ->
        Badge(badge, size = 28.dp)
        Text(stringResource(Res.string.academy_openings_band_chip, band.minElo, band.maxElo), style = MaterialTheme.typography.labelSmall.copy(color = ink), softWrap = false)
    }
}

/** Elo text of a ficha, from the tutor bands its content level covers: "Elo 1000–2000". */
@Composable
fun levelsText(f: Ficha): String {
    return eloSpanText(TutorBands.eloSpan(f.levelMin..f.levelMax))
}

@Composable
private fun sideText(side: FichaSide): String =
    stringResource(if (side == FichaSide.WHITE) Res.string.academy_openings_side_white else Res.string.academy_openings_side_black)

/** The "Como ler e escrever xadrez" card of the list: exercises [done] of [total]; [onOpen] opens the course. */
class NotationCard(val done: Int, val total: Int, val onOpen: () -> Unit)

/** Board 6c: search, side and level filters, "Princípios", ECO families that fold. */
@Composable
fun OpeningsListContent(book: FichaBook, onOpen: (Ficha) -> Unit, modifier: Modifier = Modifier, initiallyOpen: String = "", initiallyHelpOpen: Boolean = false, initiallyLevelHelpOpen: Boolean = false, notation: NotationCard? = null) {
    var query by rememberSaveable { mutableStateOf("") }
    var side by rememberSaveable { mutableStateOf(SideFilter.ALL) }
    var floor by rememberSaveable { mutableStateOf(0) } // 0 = any floor
    var open by rememberSaveable { mutableStateOf(initiallyOpen) } // ECO letters of the unfolded families, e.g. "BC"
    var ecoHelp by rememberSaveable { mutableStateOf(initiallyHelpOpen) }
    var levelHelp by rememberSaveable { mutableStateOf(initiallyLevelHelpOpen) }
    var principles by rememberSaveable { mutableStateOf(false) }
    val filtering = query.isNotBlank() || side != SideFilter.ALL || floor != 0
    val groups = OpeningBrowser.grouped(book, query, side, floor.takeIf { it != 0 })
    val c = ChessTier.colors
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Caption(stringResource(Res.string.academy_openings_crumb))
        Text(stringResource(Res.string.academy_openings_title), style = MaterialTheme.typography.headlineMedium.copy(color = c.ink))
        EcoHelp(ecoHelp) { ecoHelp = !ecoHelp }
        val hint = stringResource(Res.string.academy_openings_search)
        InkBox {
            Box(Modifier.heightMin()) {
                if (query.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge.copy(color = c.support))
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.ink),
                    cursorBrush = SolidColor(c.ink),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            SideFilter.entries.forEach { s ->
                val label = when (s) {
                    SideFilter.ALL -> Res.string.academy_openings_side_all
                    SideFilter.WHITE -> Res.string.academy_openings_side_white
                    SideFilter.BLACK -> Res.string.academy_openings_side_black
                }
                Chip(stringResource(label), side == s, Modifier.weight(1f)) { side = s }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TutorBands.all.forEach { band ->
                BandChip(band, floor == band.floor) { floor = if (floor == band.floor) 0 else band.floor }
            }
        }
        LevelHelp(levelHelp) { levelHelp = !levelHelp }
        InkBox(onClick = { principles = !principles }) {
            Caption(stringResource(Res.string.academy_openings_start_here))
            Text(stringResource(Res.string.academy_openings_principles_title), style = MaterialTheme.typography.titleMedium.copy(color = c.ink))
            Text(stringResource(Res.string.academy_openings_principles_sub), style = MaterialTheme.typography.bodyMedium.copy(color = c.support))
            if (principles) {
                listOf(
                    Res.string.academy_openings_principle_center,
                    Res.string.academy_openings_principle_develop,
                    Res.string.academy_openings_principle_castle,
                ).forEach { Text("• " + stringResource(it), style = MaterialTheme.typography.bodyMedium) }
            }
        }
        notation?.let { n ->
            InkBox(onClick = n.onOpen) {
                Caption(stringResource(Res.string.academy_openings_start_here))
                Text(stringResource(Res.string.academy_notation_card_title), style = MaterialTheme.typography.titleMedium.copy(color = c.ink))
                Text(stringResource(Res.string.academy_notation_card_sub), style = MaterialTheme.typography.bodyMedium.copy(color = c.support))
                Text(stringResource(Res.string.academy_notation_progress, n.done, n.total), style = MaterialTheme.typography.labelMedium.copy(color = c.ink))
            }
        }
        if (groups.isEmpty()) Text(stringResource(Res.string.academy_openings_empty), style = MaterialTheme.typography.bodyLarge.copy(color = c.support))
        groups.forEach { g ->
            key(g.family.eco) {
                val unfolded = filtering || g.family.eco in open
                FamilyCard(g, unfolded, onToggle = { open = if (g.family.eco in open) open.replace(g.family.eco, "") else open + g.family.eco }) {
                    g.fichas.forEach { f -> key(f.id) { FichaRow(f, onClick = { onOpen(f) }) } }
                }
            }
        }
    }
}

/** Family card: letter, name, code range and a chevron; the fichas unfold below with a smooth animation. */
@Composable
private fun FamilyCard(g: FamilyGroup, unfolded: Boolean, onToggle: () -> Unit, fichas: @Composable ColumnScope.() -> Unit) {
    val c = ChessTier.colors
    val toggle = stringResource(if (unfolded) Res.string.academy_openings_collapse else Res.string.academy_openings_expand, g.family.name)
    val turn by animateFloatAsState(if (unfolded) 90f else 0f)
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().flatShadow(c.ink, 3.dp).background(c.bubble).border(BorderStroke(1.5.dp, c.ink))
                .semantics { contentDescription = toggle }
                .clickable(role = Role.Button, onClick = onToggle).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(g.family.eco, style = MaterialTheme.typography.headlineSmall.copy(color = c.bubble, fontWeight = FontWeight.Bold), modifier = Modifier.background(c.ink).width(44.dp).padding(vertical = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(g.family.name, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(Res.string.academy_openings_eco_range, EcoGuide.range(g.family.eco)), style = MaterialTheme.typography.labelSmall.copy(color = c.support))
                Text(g.family.summary, style = MaterialTheme.typography.bodySmall.copy(color = c.support))
            }
            Text("›", style = MaterialTheme.typography.headlineMedium.copy(color = c.ink), modifier = Modifier.rotate(turn))
        }
        AnimatedVisibility(unfolded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = fichas)
        }
    }
}

/** Help line under the title ("Agrupadas pelo código ECO…") with an underlined "o que é isso?" on the right that unfolds a short explanation. */
@Composable
private fun EcoHelp(open: Boolean, onToggle: () -> Unit) {
    val c = ChessTier.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.academy_openings_eco_intro), style = MaterialTheme.typography.bodySmall.copy(color = c.support), modifier = Modifier.weight(1f))
            Text(
                stringResource(if (open) Res.string.academy_openings_eco_hide else Res.string.academy_openings_eco_what),
                style = MaterialTheme.typography.labelLarge.copy(color = c.ink, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
                modifier = Modifier.clickable(role = Role.Button, onClick = onToggle).defaultMinSize(minHeight = 48.dp).padding(vertical = 12.dp),
            )
        }
        if (open) InkBox { Text(stringResource(Res.string.academy_openings_eco_explain), style = MaterialTheme.typography.bodySmall) }
    }
}

/** "o que são as faixas?" link that unfolds the 12 tutor bands. */
@Composable
private fun LevelHelp(open: Boolean, onToggle: () -> Unit) {
    val c = ChessTier.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(if (open) Res.string.academy_openings_levels_hide else Res.string.academy_openings_levels_what),
            style = MaterialTheme.typography.labelLarge.copy(color = c.ink, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
            modifier = Modifier.clickable(role = Role.Button, onClick = onToggle).defaultMinSize(minHeight = 48.dp).padding(vertical = 12.dp),
        )
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            InkBox {
                Text(stringResource(Res.string.academy_openings_levels_intro), style = MaterialTheme.typography.bodySmall)
                TutorBands.all.forEach { band ->
                    Text(tutorBandLabel(band), style = MaterialTheme.typography.bodySmall.copy(color = c.support))
                }
            }
        }
    }
}

private fun Modifier.heightMin() = this.fillMaxWidth().defaultMinSize(minHeight = 28.dp)

@Composable
private fun FichaRow(f: Ficha, onClick: () -> Unit) {
    val line = PortugueseNotation.fromSan(f.pgn)
    // AC-ACA-21: stars and medal of this opening's training, once it was finished at least once.
    val mastery = app.chesstier.academy.training.LocalAcademyMastery.current?.book?.collectAsState()?.value?.of(MASTERY_TRACK, f.id)
    InkBox(onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(f.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(levelsText(f), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        }
        Text("${f.eco} · ${sideText(f.side)} · $line", style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support))
        mastery?.let { app.chesstier.academy.training.MasteryMark(it) }
    }
}

/** Track of the openings in the training packs and in the mastery book: the same word [TrainRoute] trains with. */
internal const val MASTERY_TRACK = "openings"

/** Ply (1-based, as the move bar counts) of the first move in [sans] written like [token] in Portuguese; null if it is not on the line. */
internal fun plyOfMove(sans: List<String>, token: String): Int? {
    fun bare(m: String) = m.trimEnd('+', '#')
    val i = sans.indexOfFirst { bare(PortugueseNotation.fromSan(it)) == bare(token) }
    return if (i < 0) null else i + 1
}

/** Plies to step through, one by one, from [from] to [to] (excluded [from]); empty when already there. */
internal fun plyPath(from: Int, to: Int): List<Int> = when {
    to > from -> (from + 1..to).toList()
    to < from -> (from - 1 downTo to).toList()
    else -> emptyList()
}

/** The move that led to [ply] (1-based) as an arrow on the line, or null at the start position. */
internal fun moveArrowAt(replay: LineReplay, ply: Int): Pair<String, String>? {
    if (ply < 1) return null
    val move = ChessGame.fromFen(replay.fens[ply - 1]).parseMove(replay.sans[ply - 1]) ?: return null
    return move.from to move.to
}

private const val STEP_MS = 320L

/** The "PLANO DAS BRANCAS" and "PLANO DAS PRETAS" boxes (AC-ACA-19): side by side when wide, stacked when narrow so the longer, explained text keeps a readable line. */
@Composable
private fun PlanBoxes(ficha: Ficha, onMove: (String) -> Unit) {
    @Composable fun plans(title: StringResource, items: List<String>, modifier: Modifier) = InkBox(modifier) {
        Caption(stringResource(title))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { NotationText(it, onMove = onMove) } }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 560.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                plans(Res.string.academy_openings_white_plans, ficha.whitePlans, Modifier)
                plans(Res.string.academy_openings_black_plans, ficha.blackPlans, Modifier)
            }
        } else {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                plans(Res.string.academy_openings_white_plans, ficha.whitePlans, Modifier.weight(1f).fillMaxHeight())
                plans(Res.string.academy_openings_black_plans, ficha.blackPlans, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** Board 6d: board on the line, move bar, why, plans, traps and the two actions. */
@Composable
fun FichaContent(
    ficha: Ficha,
    replay: LineReplay,
    onTrain: () -> Unit,
    onPlayHere: (fen: String) -> Unit,
    modifier: Modifier = Modifier,
    dueToday: Boolean = false,
    initialPly: Int = replay.sans.size,
    /** True: the ficha opens on the initial position and plays the line by itself (see [FichaReplay]). */
    autoplay: Boolean = false,
    /** False when the ficha has no training pack yet: the train button is hidden. */
    canTrain: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    var player by rememberSaveable(ficha.id, stateSaver = FichaReplaySaver) {
        mutableStateOf(if (autoplay) FichaReplay.start(reduceMotion) else FichaReplay(initialPly.coerceIn(0, replay.sans.size), false, reduceMotion))
    }
    val ply = player.ply
    val c = ChessTier.colors
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var flash by remember { mutableStateOf<String?>(null) }
    var walk by remember { mutableStateOf<Job?>(null) }
    var variant by remember(ficha.id) { mutableStateOf<Pair<FichaLine, VariantView>?>(null) }
    var planArrow by remember { mutableStateOf<Pair<String, String>?>(null) }
    val shown = variant?.second?.replay ?: replay
    // A tap on a move of the line walks there ply by ply (the board slides each piece) after scrolling to the board;
    // a bare square that is not a move of the line flashes on the board instead.
    val onMove: (String) -> Unit = { token ->
        player = player.touch()
        walk?.cancel()
        flash = null
        planArrow = null
        val target = plyOfMove(shown.sans, token)
        val focus = if (target == null) NotationTarget.resolve(token, shown.fens[ply]) else null
        walk = scope.launch {
            scroll.animateScrollTo(0)
            if (target != null) {
                for (step in plyPath(ply, target)) { player = player.seek(step, shown.sans.size); delay(STEP_MS) }
            } else if (focus is NotationFocus.Square) {
                flash = focus.square
            } else if (focus is NotationFocus.Move) {
                planArrow = focus.from to focus.to
            }
        }
    }
    // A tap on a variant travels along its line: from where it leaves the main line (or the current spot) to its end.
    val onVariant: (FichaLine?) -> Unit = { line ->
        player = player.touch()
        walk?.cancel()
        flash = null
        planArrow = null
        val view = line?.let { PlayFromHere.variant(ficha, it) }
        variant = if (line != null && view != null) line to view else null
        val target = view?.replay ?: replay
        val start = minOf(ply, view?.let { it.divergesAt - 1 } ?: ply).coerceAtMost(target.sans.size)
        player = player.seek(start, target.sans.size)
        walk = scope.launch {
            scroll.animateScrollTo(0)
            val end = if (view != null) target.sans.size else replay.sans.size
            for (step in plyPath(start, end)) { player = player.seek(step, end); delay(STEP_MS) }
        }
    }
    val arrow = moveArrowAt(shown, ply)
    LaunchedEffect(player.playing, player.ply) {
        if (player.playing) { delay(FichaReplay.STEP_MS); player = player.tick(shown.sans.size) }
    }
    BoardColumn(modifier.padding(horizontal = 16.dp, vertical = 8.dp), scroll = scroll) {
        Caption("${ficha.eco} · ${sideText(ficha.side)} · ${levelsText(ficha)}".uppercase())
        Text(ficha.name, style = MaterialTheme.typography.headlineMedium)
        ChessBoardView(
            placement = shown.fens[ply].substringBefore(' '), userColor = null, orientation = BoardOrientation.Normal,
            highlight = arrow?.let { MoveHighlight(it.first, it.second, awaitingBoard = false) },
            arrows = listOfNotNull(
                arrow?.let { BoardArrow(it.first, it.second, ArrowStyle.HINT) },
                planArrow?.let { BoardArrow(it.first, it.second, ArrowStyle.IDEA) },
            ),
            flashSquares = flash?.let { setOf(it) }.orEmpty(),
            modifier = Modifier.board().aspectRatio(1f).clickable(interactionSource = null, indication = null) { player = player.touch() },
        )
        MoveBar(shown.sans, ply, onPly = { planArrow = null; flash = null; walk?.cancel(); player = player.seek(it, shown.sans.size) })
        if (autoplay) ReplayControls(
            player, shown.sans.size,
            onToggle = { walk?.cancel(); player = if (player.playing) player.pause() else player.resume(shown.sans.size) },
            onRestart = { walk?.cancel(); planArrow = null; flash = null; player = player.restart() },
        )
        variant?.let { (line, _) ->
            Text(stringResource(Res.string.academy_openings_variant_showing, line.name), style = MaterialTheme.typography.labelMedium.copy(color = c.accent))
        }
        IntentDialogue(MoveIntents.dialogue(shown, ply))
        InkBox {
            Caption(stringResource(Res.string.academy_openings_why))
            NotationText(ficha.why, style = MaterialTheme.typography.bodyLarge, onMove = onMove)
        }
        PlanBoxes(ficha, onMove)
        InkBox {
            Caption(stringResource(Res.string.academy_openings_structure))
            NotationText(ficha.structure, onMove = onMove)
        }
        if (ficha.variations.isNotEmpty()) VariantList(ficha.variations, selected = variant?.first, onPick = onVariant)
        if (ficha.traps.isNotEmpty()) LineList(stringResource(Res.string.academy_openings_traps), ficha.traps)
        else ficha.noTrapsNote?.let { note ->
            InkBox { Caption(stringResource(Res.string.academy_openings_traps)); NotationText(note, onMove = onMove) }
        }
        if (dueToday) Text(stringResource(Res.string.academy_openings_due), style = MaterialTheme.typography.labelMedium.copy(color = c.accent))
        if (canTrain) DsButton(stringResource(Res.string.academy_openings_train), onClick = onTrain, primary = true, modifier = Modifier.fillMaxWidth())
        DsButton(stringResource(Res.string.academy_openings_play_here), onClick = { onPlayHere(shown.fens[ply]) }, modifier = Modifier.fillMaxWidth())
    }
}

/** The variants of a ficha as tappable cards: tapping travels to the variant on the board. */
@Composable
private fun VariantList(lines: List<FichaLine>, selected: FichaLine?, onPick: (FichaLine?) -> Unit) = InkBox {
    val c = ChessTier.colors
    Caption(stringResource(Res.string.academy_openings_variations))
    lines.forEach { l ->
        val on = l == selected
        Column(
            Modifier.fillMaxWidth().border(BorderStroke(if (on) 2.dp else 1.dp, if (on) c.accent else c.ink))
                .clickable(role = Role.Button) { onPick(if (on) null else l) }.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(l.name, style = MaterialTheme.typography.titleMedium.copy(color = c.ink), modifier = Modifier.weight(1f))
                Text(
                    if (on) stringResource(Res.string.academy_openings_variant_back) else stringResource(Res.string.academy_openings_variant_open) + " ›",
                    style = MaterialTheme.typography.labelMedium.copy(color = c.accent, fontWeight = FontWeight.Bold),
                )
            }
            Text(l.idea, style = MaterialTheme.typography.bodySmall.copy(color = c.support))
            Text(PortugueseNotation.fromSan(l.pgn), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Short text under the board: what the last two moves mean, as a talk between the two sides. */
@Composable
private fun IntentDialogue(talk: List<MoveIntent>) {
    if (talk.isEmpty()) return
    val c = ChessTier.colors
    InkBox {
        Caption(stringResource(Res.string.academy_openings_intent_title))
        talk.forEach { t ->
            val who = stringResource(if (t.white) Res.string.academy_openings_side_white_says else Res.string.academy_openings_side_black_says)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(who, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, color = c.ink), modifier = Modifier.widthIn(min = 64.dp))
                Text(intentText(t), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun intentText(t: MoveIntent): String = when (t.kind) {
    IntentKind.CASTLE_SHORT -> stringResource(Res.string.academy_intent_castle_short)
    IntentKind.CASTLE_LONG -> stringResource(Res.string.academy_intent_castle_long)
    IntentKind.PROMOTION -> stringResource(Res.string.academy_intent_promotion)
    IntentKind.CHECK -> stringResource(Res.string.academy_intent_check, t.square)
    IntentKind.CAPTURE -> stringResource(Res.string.academy_intent_capture, t.square)
    IntentKind.CENTER_PAWN -> stringResource(Res.string.academy_intent_center_pawn, t.square)
    IntentKind.PAWN_PUSH -> stringResource(Res.string.academy_intent_pawn_push, t.square)
    IntentKind.DEVELOP_KNIGHT -> stringResource(Res.string.academy_intent_develop_knight, t.square)
    IntentKind.DEVELOP_BISHOP -> stringResource(Res.string.academy_intent_develop_bishop, t.square)
    IntentKind.QUEEN -> stringResource(Res.string.academy_intent_queen, t.square)
    IntentKind.ROOK -> stringResource(Res.string.academy_intent_rook, t.square)
    IntentKind.KING -> stringResource(Res.string.academy_intent_king, t.square)
    IntentKind.PIECE -> stringResource(Res.string.academy_intent_piece, t.square)
}

@Composable
private fun LineList(title: String, lines: List<FichaLine>) = InkBox {
    Caption(title)
    lines.forEach { l ->
        Text(l.name, style = MaterialTheme.typography.titleMedium.copy(color = ChessTier.colors.ink))
        Text(l.idea, style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support))
        NotationText(PortugueseNotation.fromSan(l.pgn), style = MaterialTheme.typography.bodySmall)
    }
}

/** Labels follow the state (see [FichaReplay.controls]): Pausar / Continuar + Rever do início, and at the end a single Ver de novo. */
@Composable
private fun ReplayControls(player: FichaReplay, total: Int, onToggle: () -> Unit, onRestart: () -> Unit) {
    val buttons: @Composable (Modifier) -> Unit = { each ->
        player.controls(total).forEach { control ->
            val toggle = control == ReplayControl.PAUSE || control == ReplayControl.RESUME
            val label = when (control) {
                ReplayControl.PAUSE -> Res.string.academy_openings_replay_pause
                ReplayControl.RESUME -> Res.string.academy_openings_replay_resume
                ReplayControl.RESTART -> Res.string.academy_openings_replay_restart
                ReplayControl.AGAIN -> Res.string.academy_openings_replay_again
            }
            DsButton(stringResource(label), onClick = if (toggle) onToggle else onRestart, primary = toggle || control == ReplayControl.AGAIN, modifier = each)
        }
    }
    // Side by side while there is room; stacked in the narrow panel of the landscape screen, so no label breaks (#570).
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 340.dp) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.fillMaxWidth()) }
        else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { buttons(Modifier.weight(1f)) }
    }
}

private val FichaReplaySaver = androidx.compose.runtime.saveable.listSaver<FichaReplay, Any>(
    save = { listOf(it.ply, it.playing, it.reduceMotion) },
    restore = { FichaReplay(it[0] as Int, it[1] as Boolean, it[2] as Boolean) },
)

/** "1. e4 e5 2. Cf3 Cc6" with the current move filled, and arrows to step. */
@Composable
private fun MoveBar(sans: List<String>, ply: Int, onPly: (Int) -> Unit) {
    val c = ChessTier.colors
    val prev = stringResource(Res.string.academy_openings_prev)
    val next = stringResource(Res.string.academy_openings_next)
    Row(Modifier.fillMaxWidth().border(BorderStroke(1.5.dp, c.ink)).background(c.bubble), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.defaultMinSize(48.dp, 48.dp).semantics { contentDescription = prev }.clickable(role = Role.Button, enabled = ply > 0) { onPly(ply - 1) }, contentAlignment = Alignment.Center) { Text("‹", style = MaterialTheme.typography.titleLarge) }
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val firstShown = if (ply >= 1) ((ply - 1) / 2) * 2 else 0
            sans.withIndex().filter { it.index in firstShown until firstShown + 4 }.forEach { (i, san) ->
                val label = (if (i % 2 == 0) "${i / 2 + 1}. " else "") + PortugueseNotation.fromSan(san)
                val current = i == ply - 1
                Text(
                    label,
                    Modifier.background(if (current) c.ink else c.bubble).padding(horizontal = 6.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge.copy(color = if (current) c.bubble else c.ink, fontWeight = if (current) FontWeight.Bold else FontWeight.Normal),
                    softWrap = false,
                )
            }
        }
        Box(Modifier.defaultMinSize(48.dp, 48.dp).semantics { contentDescription = next }.clickable(role = Role.Button, enabled = ply < sans.size) { onPly(ply + 1) }, contentAlignment = Alignment.Center) { Text("›", style = MaterialTheme.typography.titleLarge) }
    }
}

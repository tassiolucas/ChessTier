package app.chesstier.ui.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.badge.Collectible
import app.chesstier.badge.CollectibleState
import app.chesstier.badge.collectibles
import app.chesstier.badge.unlockedTutorBoards
import app.chesstier.journey.BoardPreference
import app.chesstier.resources.collectibles_boards_progress
import app.chesstier.resources.tutor_boards_open
import app.chesstier.resources.collectibles_videos_desc
import app.chesstier.resources.collectibles_videos_open
import app.chesstier.resources.collectibles_videos_title
import app.chesstier.dev.released
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.badge_delivered_by_lead
import app.chesstier.resources.badge_title_generic
import app.chesstier.resources.badge_title_sarah
import app.chesstier.resources.badge_unlocked_label
import app.chesstier.resources.badge_unlocked_none
import app.chesstier.resources.badge_unlocked_training
import app.chesstier.resources.collectibles_conquest
import app.chesstier.resources.collectibles_count
import app.chesstier.resources.collectibles_detail_plate
import app.chesstier.ui.PlatformBackHandler
import app.chesstier.ui.chest.ChestEntryCard
import app.chesstier.ui.chest.ChestListScreen
import app.chesstier.resources.collectibles_eyebrow
import app.chesstier.resources.collectibles_floor_earned
import app.chesstier.resources.collectibles_floor_in_play
import app.chesstier.resources.collectibles_floor_locked
import app.chesstier.resources.collectibles_future_boards
import app.chesstier.resources.collectibles_future_boards_desc
import app.chesstier.resources.collectibles_future_portraits
import app.chesstier.resources.collectibles_future_portraits_desc
import app.chesstier.resources.collectibles_future_title
import app.chesstier.resources.collectibles_hint
import app.chesstier.resources.collectibles_section_badges
import app.chesstier.resources.collectibles_soon
import app.chesstier.resources.collectibles_subtitle
import app.chesstier.resources.collectibles_title
import app.chesstier.resources.collectibles_tutor_label
import app.chesstier.resources.collectibles_unknown
import app.chesstier.ui.ChessTier
import app.chesstier.ui.flatShadow
import app.chesstier.ui.hairline
import androidx.compose.ui.platform.testTag
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.kit.SpeechBubble
import app.chesstier.ui.kit.TailSide
import app.chesstier.ui.kit.dashPattern
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val PER_ROW = 3
/** "yyyy-MM-dd" prefix of the ISO timestamp. */
private const val DATE_CHARS = 10
private val CARD_HEIGHT = 112.dp
private val SEAL_SHADOW = 4.dp

/**
 * Colecionáveis tab (boards 8a/8b): the 12 insignias as earned / in play / locked, future collections,
 * and, for an earned one, the detail with the tutor's line.
 */
@Composable
fun CollectiblesScreen(
    journey: JourneyProgress,
    modifier: Modifier = Modifier,
    devMode: Boolean = false,
    videosUnlocked: Int = 0,
    onOpenVideos: () -> Unit = {},
    onOpenBoards: () -> Unit = {},
    chestOwned: Set<String> = emptySet(),
    chestFresh: Set<String> = emptySet(),
    onChestSeen: (String) -> Unit = {},
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val items = collectibles(journey).released(devMode)
    val open = items.firstOrNull { it.opponentId == selected && it.earned }
    // AC-TAB-10 (#913): the detail is local to the tab (nothing on the back stack), so the system Back closes it like the arrow does.
    // AC-TRE-31 / AC-LAY-19: the chest list is local to the tab as well, same Back rule.
    var chestList by rememberSaveable { mutableStateOf(false) }
    PlatformBackHandler(enabled = open != null || chestList) { if (open != null) selected = null else chestList = false }
    when {
        open != null -> CollectibleDetail(open, items.size, onBack = { selected = null }, modifier)
        chestList -> ChestListScreen(chestOwned, chestFresh, onChestSeen, onBack = { chestList = false }, modifier)
        else -> CollectiblesGrid(
            items, onOpen = { selected = it.opponentId }, onOpenBoards = onOpenBoards, boardsUnlocked = unlockedTutorBoards(journey).size,
            onOpenVideos = onOpenVideos, videosUnlocked = videosUnlocked, modifier = modifier,
            chestOwned = chestOwned, chestFresh = chestFresh, onOpenChest = { chestList = true },
        )
    }
}

@Composable
private fun CollectiblesGrid(items: List<Collectible>, onOpen: (Collectible) -> Unit, onOpenBoards: () -> Unit, boardsUnlocked: Int, onOpenVideos: () -> Unit, videosUnlocked: Int, chestOwned: Set<String>, chestFresh: Set<String>, onOpenChest: () -> Unit, modifier: Modifier) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.collectibles_eyebrow), style = ChessTier.type.plate, color = colors.support)
            Text(stringResource(Res.string.collectibles_title), style = ChessTier.type.characterName.copy(fontSize = 32.sp), color = colors.ink)
            Text(stringResource(Res.string.collectibles_subtitle), style = ChessTier.type.speech, color = colors.support)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.collectibles_section_badges), style = ChessTier.type.plate, color = colors.ink)
            Text(stringResource(Res.string.collectibles_count, items.count { it.earned }, items.size), style = ChessTier.type.plate, color = colors.ink)
        }
        items.chunked(PER_ROW).forEach { row ->
            // Cards grow with the text (font 1,3 wraps the floor caption); the row evens them out to the tallest.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { item -> CollectibleCard(item, onOpen, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        Text(stringResource(Res.string.collectibles_hint), style = ChessTier.type.plate.copy(fontSize = 12.sp), color = colors.support)
        Text(stringResource(Res.string.collectibles_future_title), style = ChessTier.type.plate, color = colors.ink)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BoardsEntryCard(boardsUnlocked, items.size, onOpenBoards, Modifier.weight(1f))
            VideosEntryCard(videosUnlocked, items.size, onOpenVideos, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FutureCard(Res.string.collectibles_future_portraits, Res.string.collectibles_future_portraits_desc, Modifier.weight(1f))
            ChestEntryCard(chestOwned, chestFresh.isNotEmpty(), onOpenChest, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CollectibleCard(item: Collectible, onOpen: (Collectible) -> Unit, modifier: Modifier) {
    val colors = ChessTier.colors
    val locked = item.state == CollectibleState.Locked
    val state = when (item.state) {
        CollectibleState.Earned -> earnedBadge(item.opponentId, colors.accent)
        CollectibleState.InPlay -> BadgeState.InPlay
        CollectibleState.Locked -> BadgeState.Locked
    }
    val caption = when (item.state) {
        CollectibleState.Earned -> Res.string.collectibles_floor_earned
        CollectibleState.InPlay -> Res.string.collectibles_floor_in_play
        CollectibleState.Locked -> Res.string.collectibles_floor_locked
    }
    SealCard(
        locked = locked,
        name = if (locked) stringResource(Res.string.collectibles_unknown) else Roster.byId(item.opponentId)?.name.orEmpty(),
        caption = stringResource(caption, item.floor),
        modifier = modifier,
        onClick = if (item.earned) ({ onOpen(item) }) else null,
    ) { Badge(state, size = 56.dp) }
}

/**
 * The card of board 8a, shared by the insignias and the chest list: [locked] is dashed, the rest is a bubble with the 2 dp line
 * (and the flat shadow when [shadow], the "conquistado" look); [art] sits above the name and the caption.
 */
@Composable
internal fun SealCard(
    locked: Boolean,
    name: String,
    caption: String,
    modifier: Modifier = Modifier,
    shadow: Boolean = false,
    onClick: (() -> Unit)? = null,
    art: @Composable () -> Unit,
) {
    val colors = ChessTier.colors
    val frame = when {
        locked -> Modifier.dashedFrame()
        shadow -> Modifier.flatShadow(colors.ink, SEAL_SHADOW).background(colors.bubble).hairline(colors.ink)
        else -> Modifier.background(colors.bubble).hairline(colors.ink)
    }
    val tap = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Column(
        modifier.heightIn(min = CARD_HEIGHT).then(frame).then(tap).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        art()
        Text(name, style = ChessTier.type.action.copy(fontSize = 14.sp), color = if (locked) colors.support else colors.ink, textAlign = TextAlign.Center)
        Text(caption, style = ChessTier.type.plate.copy(fontSize = 10.sp), color = colors.support, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FutureCard(title: org.jetbrains.compose.resources.StringResource, description: org.jetbrains.compose.resources.StringResource, modifier: Modifier) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxHeight().dashedFrame().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = ChessTier.type.action.copy(fontSize = 15.sp), color = colors.ink)
        Text(stringResource(description), style = ChessTier.type.speech.copy(fontSize = 14.sp, lineHeight = 18.sp), color = colors.support)
        Text(stringResource(Res.string.collectibles_soon), style = ChessTier.type.plate, color = colors.ink)
    }
}

/** Entry to Tabuleiros dos tutores (#495): a live collection, so solid frame, progress and a chevron. */
@Composable
private fun BoardsEntryCard(unlocked: Int, total: Int, onOpen: () -> Unit, modifier: Modifier) = CollectionEntryCard(
    stringResource(Res.string.collectibles_future_boards), stringResource(Res.string.collectibles_future_boards_desc),
    stringResource(Res.string.collectibles_boards_progress, unlocked, total), stringResource(Res.string.tutor_boards_open), onOpen, modifier,
)

/** Entry to Vídeos (#532, AC-TAB-07): a live collection like Tabuleiros, with "N DE M ›". */
@Composable
private fun VideosEntryCard(unlocked: Int, total: Int, onOpen: () -> Unit, modifier: Modifier) = CollectionEntryCard(
    stringResource(Res.string.collectibles_videos_title), stringResource(Res.string.collectibles_videos_desc),
    stringResource(Res.string.collectibles_boards_progress, unlocked, total), stringResource(Res.string.collectibles_videos_open), onOpen, modifier,
)

/**
 * A live card of the COLEÇÕES section (board 8a): action title, line, and the plate "N DE M ›". [mark] is an extra plate above the
 * progress (the chest uses it for "NOVO"); [label] is what the screen reader says.
 */
@Composable
internal fun CollectionEntryCard(title: String, description: String, progress: String, label: String, onOpen: () -> Unit, modifier: Modifier, mark: String? = null, markTag: String? = null) {
    val colors = ChessTier.colors
    Column(
        modifier.fillMaxHeight().background(colors.bubble).border(2.dp, colors.ink).semantics { contentDescription = label }
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = ChessTier.type.action.copy(fontSize = 15.sp), color = colors.ink)
        Text(description, style = ChessTier.type.speech.copy(fontSize = 14.sp, lineHeight = 18.sp), color = colors.support, modifier = Modifier.weight(1f))
        if (mark != null) Text(mark, style = ChessTier.type.plate, color = colors.ink, modifier = if (markTag != null) Modifier.testTag(markTag) else Modifier)
        Text(progress, style = ChessTier.type.plate, color = colors.ink)
    }
}

@Composable
internal fun Modifier.dashedFrame(): Modifier {
    val color = ChessTier.colors.support
    return drawBehind {
        val line = 1.dp.toPx()
        drawRect(color, style = Stroke(line, pathEffect = dashPattern(line)))
    }
}

/** Board 8b: art, name, tutor, tutor's goodbye line and what the insignia unlocked. */
@Composable
internal fun CollectibleDetail(item: Collectible, total: Int, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val tutor = checkNotNull(Roster.byId(item.opponentId)) { "unknown opponent ${item.opponentId}" }
    val nextName = Roster.forFloor(item.floor + 1)?.name
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("‹", style = ChessTier.type.characterName.copy(fontSize = 28.sp), color = colors.ink, modifier = Modifier.clickable(onClick = onBack).padding(horizontal = 8.dp))
            Text(stringResource(Res.string.collectibles_detail_plate, item.floor, total), style = ChessTier.type.plate, color = colors.support)
        }
        Box(Modifier.padding(vertical = 24.dp).size(220.dp), contentAlignment = Alignment.Center) {
            val art = InsigniaImages.reward(item.opponentId)
            if (art != null) androidx.compose.foundation.Image(painterResource(art), contentDescription = null, modifier = Modifier.size(220.dp))
            else Badge(BadgeState.Earned(colors.accent), size = 200.dp)
        }
        val insigniaName = stringResource(BadgeEarnedTexts.insigniaName(item.opponentId))
        Text(
            if (item.opponentId == "sarah") stringResource(Res.string.badge_title_sarah) else stringResource(Res.string.badge_title_generic, insigniaName),
            style = ChessTier.type.speech.copy(fontSize = 34.sp, lineHeight = 40.sp), color = colors.ink, textAlign = TextAlign.Center,
        )
        Text(
            buildAnnotatedString {
                append(stringResource(Res.string.badge_delivered_by_lead))
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(tutor.name) }
            },
            style = ChessTier.type.speech.copy(fontStyle = FontStyle.Italic), color = colors.support,
            modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
        )
        InsigniaTutorPortrait(item.opponentId, tutor.name, Modifier.padding(bottom = 12.dp)) // AC-AUL-39 (#170)
        SpeechBubble(text = BadgeEarnedTexts.farewell(item.opponentId, nextName), hasMore = false, tailSide = TailSide.Start)
        item.conquest?.let { c ->
            Text(
                stringResource(Res.string.collectibles_conquest, c.date.take(DATE_CHARS), c.elo),
                style = ChessTier.type.plate, color = colors.support, modifier = Modifier.padding(top = 16.dp),
            )
        }
        Row(Modifier.padding(top = 20.dp).fillMaxWidth().height(IntrinsicSize.Min).hairline(colors.ink)) {
            DetailCell(stringResource(Res.string.collectibles_tutor_label), tutor.name, Modifier.weight(1f))
            Box(Modifier.width(1.dp).fillMaxHeight().background(colors.ink))
            DetailCell(
                stringResource(Res.string.badge_unlocked_label),
                nextName?.let { stringResource(Res.string.badge_unlocked_training, it) } ?: stringResource(Res.string.badge_unlocked_none),
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DetailCell(label: String, value: String, modifier: Modifier) {
    val colors = ChessTier.colors
    Column(modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = ChessTier.type.plate, color = colors.support)
        Text(value, style = ChessTier.type.action.copy(fontSize = 20.sp), color = colors.ink)
    }
}

/** The earned insignia as drawn in the grid: the real small art when the opponent has one, else the placeholder. */
internal fun earnedBadge(opponentId: String, darkSquare: androidx.compose.ui.graphics.Color): BadgeState.Earned =
    BadgeState.Earned(darkSquare, InsigniaImages.small(opponentId))

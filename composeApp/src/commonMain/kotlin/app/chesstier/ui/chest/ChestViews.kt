package app.chesstier.ui.chest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.training.BodyText
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.academy.training.Overline
import app.chesstier.academy.training.TrainingHeader
import app.chesstier.celebration.CelebrationKind
import app.chesstier.chest.ChestCatalog
import app.chesstier.chest.ChestItem
import app.chesstier.chest.ChestKind
import app.chesstier.chest.ChestOpening
import app.chesstier.chest.ChestRarity
import app.chesstier.chest.ChestTrigger
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.CommonBoards
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.chest_caption_new
import app.chesstier.resources.chest_collection_count
import app.chesstier.resources.chest_collection_desc
import app.chesstier.resources.chest_collection_empty
import app.chesstier.resources.chest_collection_open
import app.chesstier.resources.chest_collection_title
import app.chesstier.resources.chest_continue
import app.chesstier.resources.chest_duplicate
import app.chesstier.resources.chest_kind_board
import app.chesstier.resources.chest_kind_line
import app.chesstier.resources.chest_kind_pieces
import app.chesstier.resources.chest_kind_portrait
import app.chesstier.resources.chest_list_plate
import app.chesstier.resources.chest_list_subtitle
import app.chesstier.resources.chest_new
import app.chesstier.resources.chest_new_line
import app.chesstier.resources.chest_origin_exam
import app.chesstier.resources.chest_origin_label
import app.chesstier.resources.chest_origin_stars
import app.chesstier.resources.chest_origin_workout
import app.chesstier.resources.chest_rarity_common
import app.chesstier.resources.chest_rarity_epic
import app.chesstier.resources.chest_rarity_label
import app.chesstier.resources.chest_rarity_rare
import app.chesstier.resources.chest_section_items
import app.chesstier.resources.chest_title_exam
import app.chesstier.resources.chest_title_stars
import app.chesstier.resources.chest_title_workout
import app.chesstier.resources.collectibles_boards_progress
import app.chesstier.resources.collectibles_unknown
import app.chesstier.resources.nav_back
import app.chesstier.ui.ChessTier
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.PieceGlyph
import app.chesstier.ui.ScreenInsetsFrame
import app.chesstier.ui.TutorArt
import app.chesstier.ui.TutorPlaceholder
import app.chesstier.ui.badge.CollectionEntryCard
import app.chesstier.ui.badge.SealCard
import app.chesstier.ui.badge.StatCell
import app.chesstier.ui.flatShadow
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.LocalButtonTextAudit
import app.chesstier.ui.kit.SpeechBubble
import app.chesstier.ui.kit.TailSide
import app.chesstier.ui.rememberCelebration
import app.chesstier.ui.rememberPieceSet
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

const val CHEST_TAG = "chest-opening"
const val CHEST_CONTINUE_TAG = "chest-continue"
const val CHEST_NEW_TAG = "chest-new"
const val CHEST_COLLECTION_TAG = "chest-collection"
const val CHEST_LIST_TAG = "chest-list"

@Composable
private fun rarityLabel(r: ChestRarity) = stringResource(
    when (r) {
        ChestRarity.COMMON -> Res.string.chest_rarity_common
        ChestRarity.RARE -> Res.string.chest_rarity_rare
        ChestRarity.EPIC -> Res.string.chest_rarity_epic
    },
)

/** O nome do item como a pessoa lê: "Tabuleiro Spatial", "Peças de Raffi", "Retrato de Carol", "Fala rara de Igor". */
@Composable
fun chestItemName(item: ChestItem): String {
    val tutor = Roster.byId(item.ref)?.name.orEmpty()
    return when (item.kind) {
        ChestKind.BOARD -> stringResource(Res.string.chest_kind_board, CommonBoardSet.fromId(item.ref).displayName)
        ChestKind.PIECES -> stringResource(Res.string.chest_kind_pieces, tutor)
        ChestKind.PORTRAIT -> stringResource(Res.string.chest_kind_portrait, tutor)
        ChestKind.LINE -> stringResource(Res.string.chest_kind_line, tutor)
    }
}

/**
 * The art of the item, made of what the app already has: board colours, the tutor's pieces, the tutor's portrait (also for a rare line, which has no art of its own;
 * a tutor without a portrait gets the placeholder). [elevated] adds the flat shadow of the reward moments.
 */
@Composable
fun ChestItemArt(item: ChestItem, size: Dp, modifier: Modifier = Modifier, elevated: Boolean = false) {
    val colors = ChessTier.colors
    val frame = (if (elevated) modifier.flatShadow(colors.ink, ART_SHADOW) else modifier)
    when (item.kind) {
        ChestKind.BOARD -> {
            val sq = CommonBoards.of(CommonBoardSet.fromId(item.ref)).skin.day
            Canvas(frame.size(size).hairline(colors.ink)) {
                val cell = this.size.width / 4f
                for (r in 0 until 4) for (c in 0 until 4) drawRect(Color(if ((r + c) % 2 == 0) sq.light else sq.dark), Offset(c * cell, r * cell), Size(cell, cell))
            }
        }
        ChestKind.PIECES -> {
            val tutor = checkNotNull(Roster.byId(item.ref)) { "unknown tutor ${item.ref}" }
            val board = OpponentBoards.forOpponent(tutor)
            val set = rememberPieceSet(board.pieces)
            Row(frame.size(size, size / 2).background(Color(board.skin.day.light)).hairline(colors.ink)) {
                Box(Modifier.weight(1f).background(Color(board.skin.day.dark))) { PieceGlyph('N', Modifier.fillMaxSize(), pieces = set) }
                Box(Modifier.weight(1f)) { PieceGlyph('q', Modifier.fillMaxSize(), pieces = set) }
            }
        }
        ChestKind.PORTRAIT, ChestKind.LINE -> TutorPortrait(item.ref, modifier, size)
    }
}

/**
 * Tutors whose bust is not the approved reference: in the chest screens they show the [TutorPlaceholder] ("better empty than the wrong photo").
 * Only the chest is affected; the other screens keep using [TutorArt].
 */
internal val CHEST_PORTRAIT_NOT_APPROVED = setOf("raffi")

/** The tutor's portrait the app already has (bust_hd, else bust); a tutor without art, or without the approved one, gets the [TutorPlaceholder] of the main. */
@Composable
private fun TutorPortrait(tutorId: String, modifier: Modifier, size: Dp) {
    val tutor = Roster.byId(tutorId)
    val art = if (tutorId in CHEST_PORTRAIT_NOT_APPROVED) null else TutorArt.bustHd(tutorId) ?: tutor?.let { TutorArt.bust(it.name) }
    if (art != null) Image(painterResource(art), contentDescription = null, modifier = modifier.size(size))
    else TutorPlaceholder(tutor?.name ?: tutorId, modifier.size(size))
}

private val ART_SHADOW = 8.dp
private val ART_SIZE = 200.dp
private val COMPACT_ART = 60.dp
private val COMPACT_HEIGHT = 480.dp
private val LIST_ART = 56.dp
private const val PER_ROW = 3

/**
 * The chest reward (AC-TRE-31, AC-LAY-19): a full screen like boards 2h and 8b, not a popup. Plate, the art of the piece, title in ink,
 * an italic line, the RARIDADE / ORIGEM table and a primary "Continuar" at the foot. Same entrance as the other end screens (Reduzir movimento
 * shows the final picture at once; sound as the other celebrations).
 */
@Composable
fun ChestOpenCelebration(opening: ChestOpening, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val kind = CelebrationKind.TRAINING
    val frame = rememberCelebration(kind, cardCount = 1)
    val audit = LocalButtonTextAudit.current ?: {}
    val item = opening.item
    val title = when (opening.trigger) {
        ChestTrigger.WORKOUT -> Res.string.chest_title_workout
        ChestTrigger.THREE_STARS -> Res.string.chest_title_stars
        ChestTrigger.EXAM -> Res.string.chest_title_exam
    }
    val origin = when (opening.trigger) {
        ChestTrigger.WORKOUT -> Res.string.chest_origin_workout
        ChestTrigger.THREE_STARS -> Res.string.chest_origin_stars
        ChestTrigger.EXAM -> Res.string.chest_origin_exam
    }
    Box(modifier.fillMaxSize().background(colors.background).clickable(interactionSource = null, indication = null, onClick = {}).testTag(CHEST_TAG)) {
        ScreenInsetsFrame(immersive = false, showsBottomBar = false) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // Landscape (or a very short window): tighter gaps and a smaller piece so the title and the table stay near the top.
                val compact = maxHeight < COMPACT_HEIGHT
                val artSize = if (compact) COMPACT_ART else ART_SIZE
                DiamondConfetti(Modifier.align(Alignment.TopCenter), frame.confetti, kind.intensity)
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 24.dp)) {
                    // Content scrolls; "Continuar" is a fixed footer, as in the insignia screen (#475).
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.height(if (compact) 8.dp else 40.dp))
                        Overline(stringResource(title), align = TextAlign.Center)
                        Spacer(Modifier.height(if (compact) 8.dp else 32.dp))
                        Box(Modifier.graphicsLayer { alpha = frame.cards[0]; scaleX = frame.titleScale; scaleY = frame.titleScale }.padding(end = ART_SHADOW, bottom = ART_SHADOW)) {
                            ChestItemArt(item, if (item.kind == ChestKind.PIECES) artSize * 1.4f else artSize, elevated = item.kind == ChestKind.BOARD || item.kind == ChestKind.PIECES)
                        }
                        Spacer(Modifier.height(if (compact) 8.dp else 28.dp))
                        Text(
                            chestItemName(item), style = ChessTier.type.speech.copy(fontSize = 36.sp, lineHeight = 42.sp), color = colors.ink,
                            textAlign = TextAlign.Center, onTextLayout = audit,
                        )
                        Spacer(Modifier.height(6.dp))
                        if (opening.duplicate) BodyText(stringResource(Res.string.chest_duplicate, opening.xp), italic = true, align = TextAlign.Center, color = colors.support)
                        else BodyText(stringResource(Res.string.chest_new_line), Modifier.testTag(CHEST_NEW_TAG), italic = true, align = TextAlign.Center, color = colors.support)
                        if (item.kind == ChestKind.LINE) {
                            Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
                            SpeechBubble(text = item.text.orEmpty(), hasMore = false, tailSide = TailSide.Start)
                        }
                        Spacer(Modifier.height(if (compact) 8.dp else 24.dp))
                        Row(Modifier.fillMaxWidth().graphicsLayer { alpha = frame.cards[0] }.height(IntrinsicSize.Min).hairline(colors.ink)) {
                            StatCell(stringResource(Res.string.chest_rarity_label), rarityLabel(item.rarity), Modifier.weight(1f), small = true)
                            Box(Modifier.width(HAIRLINE_WIDTH).fillMaxHeight().background(colors.ink))
                            StatCell(stringResource(Res.string.chest_origin_label), stringResource(origin), Modifier.weight(1f), small = true)
                        }
                    }
                    ChessButton(
                        stringResource(Res.string.chest_continue), ButtonKind.Primary, onContinue,
                        Modifier.fillMaxWidth().padding(top = if (compact) 8.dp else 12.dp).testTag(CHEST_CONTINUE_TAG),
                    )
                }
            }
        }
    }
}

/** The card of the COLEÇÕES section (board 8a) that opens the chest list: action title, line, and the plate "N DE 21 ›" (plus "NOVO" while there is something unseen). */
@Composable
fun ChestEntryCard(owned: Set<String>, hasNew: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) = CollectionEntryCard(
    stringResource(Res.string.chest_collection_title), stringResource(Res.string.chest_collection_desc),
    stringResource(Res.string.collectibles_boards_progress, owned.count { id -> ChestCatalog.items.any { it.id == id } }, ChestCatalog.items.size),
    stringResource(Res.string.chest_collection_open), onOpen, modifier.testTag(CHEST_COLLECTION_TAG),
    mark = if (hasNew) stringResource(Res.string.chest_new).uppercase() else null, markTag = CHEST_NEW_TAG,
)

/**
 * The chest list (tab-local like the insignia detail): header of the Academia, title and line like board 8a, then the seals of 8a:
 * what came out of the chest is a card with the flat shadow, what did not is dashed. Tapping an owned item clears its "novo".
 */
@Composable
fun ChestListScreen(owned: Set<String>, fresh: Set<String>, onSeen: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val mine = ChestCatalog.items.count { it.id in owned }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TrainingHeader(stringResource(Res.string.chest_list_plate), onBack, stringResource(Res.string.nav_back))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.chest_collection_title), style = ChessTier.type.characterName.copy(fontSize = 32.sp), color = colors.ink)
            Text(stringResource(Res.string.chest_list_subtitle), style = ChessTier.type.speech, color = colors.support)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.chest_section_items), style = ChessTier.type.plate, color = colors.ink)
            Text(stringResource(Res.string.chest_collection_count, mine, ChestCatalog.items.size), style = ChessTier.type.plate, color = colors.ink)
        }
        Column(Modifier.fillMaxWidth().testTag(CHEST_LIST_TAG), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ChestCatalog.items.chunked(PER_ROW).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { item -> ChestSeal(item, item.id in owned, item.id in fresh, onSeen, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(PER_ROW - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
        if (mine == 0) Text(stringResource(Res.string.chest_collection_empty), style = ChessTier.type.speech.copy(fontSize = 14.sp), color = colors.support)
    }
}

@Composable
private fun ChestSeal(item: ChestItem, owned: Boolean, isNew: Boolean, onSeen: (String) -> Unit, modifier: Modifier) {
    val rarity = rarityLabel(item.rarity)
    SealCard(
        locked = !owned,
        name = if (owned) chestItemName(item) else stringResource(Res.string.collectibles_unknown),
        caption = if (isNew) stringResource(Res.string.chest_caption_new, rarity) else rarity,
        modifier = if (isNew) modifier.testTag(CHEST_NEW_TAG) else modifier,
        shadow = true,
        onClick = if (owned) ({ onSeen(item.id) }) else null,
    ) { if (owned) ChestItemArt(item, LIST_ART) else Badge(BadgeState.Locked, size = LIST_ART) }
}

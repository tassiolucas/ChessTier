package app.chesstier.ui.chest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.academy.training.HardCard
import app.chesstier.academy.training.Overline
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
import app.chesstier.resources.chest_collection_count
import app.chesstier.resources.chest_collection_empty
import app.chesstier.resources.chest_collection_title
import app.chesstier.resources.chest_continue
import app.chesstier.resources.chest_duplicate
import app.chesstier.resources.chest_kind_board
import app.chesstier.resources.chest_kind_line
import app.chesstier.resources.chest_kind_pieces
import app.chesstier.resources.chest_kind_portrait
import app.chesstier.resources.chest_new
import app.chesstier.resources.chest_overline
import app.chesstier.resources.chest_rarity_common
import app.chesstier.resources.chest_rarity_epic
import app.chesstier.resources.chest_rarity_rare
import app.chesstier.resources.chest_title_exam
import app.chesstier.resources.chest_title_stars
import app.chesstier.resources.chest_title_workout
import app.chesstier.ui.ChessTier
import app.chesstier.ui.PieceGlyph
import app.chesstier.ui.TutorArt
import app.chesstier.ui.good
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.kit.LocalButtonTextAudit
import app.chesstier.ui.rememberCelebration
import app.chesstier.ui.rememberPieceSet
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

const val CHEST_TAG = "chest-opening"
const val CHEST_CONTINUE_TAG = "chest-continue"
const val CHEST_NEW_TAG = "chest-new"
const val CHEST_COLLECTION_TAG = "chest-collection"

private fun rarityColor(r: ChestRarity, ink: Color, accent: Color, good: Color) = when (r) {
    ChestRarity.COMMON -> ink
    ChestRarity.RARE -> good
    ChestRarity.EPIC -> accent
}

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

/** A arte do item, feita do que já existe no app: cores do tabuleiro, peças do tutor, retrato do tutor ou a fala. */
@Composable
fun ChestItemArt(item: ChestItem, size: Dp, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    when (item.kind) {
        ChestKind.BOARD -> {
            val sq = CommonBoards.of(CommonBoardSet.fromId(item.ref)).skin.day
            Canvas(modifier.size(size)) {
                val cell = this.size.width / 4f
                for (r in 0 until 4) for (c in 0 until 4) drawRect(Color(if ((r + c) % 2 == 0) sq.light else sq.dark), Offset(c * cell, r * cell), Size(cell, cell))
            }
        }
        ChestKind.PIECES -> {
            val tutor = checkNotNull(Roster.byId(item.ref)) { "unknown tutor ${item.ref}" }
            val board = OpponentBoards.forOpponent(tutor)
            val set = rememberPieceSet(board.pieces)
            Row(modifier.size(size, size / 2).background(Color(board.skin.day.light))) {
                Box(Modifier.weight(1f).background(Color(board.skin.day.dark))) { PieceGlyph('N', Modifier.fillMaxSize(), pieces = set) }
                Box(Modifier.weight(1f)) { PieceGlyph('q', Modifier.fillMaxSize(), pieces = set) }
            }
        }
        ChestKind.PORTRAIT -> {
            val art = TutorArt.bustHd(item.ref) ?: Roster.byId(item.ref)?.let { TutorArt.bust(it.name) }
            if (art != null) Image(painterResource(art), contentDescription = null, modifier = modifier.size(size))
            else Box(modifier.size(size).background(colors.bubble))
        }
        ChestKind.LINE -> Box(modifier.widthIn(max = size * 2).background(colors.bubble).border(1.dp, colors.ink).padding(12.dp)) {
            Text("“${item.text.orEmpty()}”", style = ChessTier.type.speech.copy(fontStyle = FontStyle.Italic, fontSize = 16.sp), color = colors.ink, textAlign = TextAlign.Center)
        }
    }
}

/** O baú que abre: tampa sobe, o item aparece. [openness] é 0 (fechado) a 1 (aberto). */
@Composable
private fun ChestBox(openness: Float, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val wood = Color(0xFF8A5A2B)
    // The raised lid needs room above the body, so the canvas is tall and clips what it draws.
    Canvas(modifier.size(120.dp, 120.dp).clipToBounds()) {
        val w = size.width; val h = size.height
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx())
        val bodyTop = h * 0.62f
        drawRect(wood, Offset(0f, bodyTop), Size(w, h - bodyTop))
        drawRect(colors.ink, Offset(0f, bodyTop), Size(w, h - bodyTop), style = stroke)
        rotate(-openness * 26f, pivot = Offset(0f, bodyTop)) {
            drawRect(wood, Offset(0f, bodyTop - h * 0.2f), Size(w, h * 0.2f))
            drawRect(colors.ink, Offset(0f, bodyTop - h * 0.2f), Size(w, h * 0.2f), style = stroke)
        }
        drawRect(colors.accent, Offset(w * 0.44f, bodyTop - h * 0.04f), Size(w * 0.12f, h * 0.16f))
    }
}

/**
 * O baú aberto (AC-TRE-31): animação curta com som, que respeita Reduzir movimento (a imagem final de uma vez) e o mudo
 * (mesmo caminho das outras celebrações). Mostra o item, a raridade, "NOVO" ou o XP do repetido.
 */
@Composable
fun ChestOpenCelebration(opening: ChestOpening, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val frame = rememberCelebration(CelebrationKind.TRAINING, cardCount = 1)
    val audit = LocalButtonTextAudit.current ?: {}
    val item = opening.item
    val title = when (opening.trigger) {
        ChestTrigger.WORKOUT -> Res.string.chest_title_workout
        ChestTrigger.THREE_STARS -> Res.string.chest_title_stars
        ChestTrigger.EXAM -> Res.string.chest_title_exam
    }
    val opened = (frame.confetti * 2f).coerceAtMost(1f) // the lid goes up in the first half
    Box(
        modifier.fillMaxSize().background(colors.ink.copy(alpha = 0.55f)).clickable(interactionSource = null, indication = null, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        DiamondConfetti(Modifier.align(Alignment.TopCenter), frame.confetti, CelebrationKind.TRAINING.intensity)
        HardCard(Modifier.padding(horizontal = 24.dp, vertical = 16.dp).widthIn(max = 360.dp).fillMaxWidth().heightIn(max = 600.dp).testTag(CHEST_TAG)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Overline(stringResource(Res.string.chest_overline), align = TextAlign.Center)
                Text(stringResource(title), style = ChessTier.type.characterName.copy(color = colors.good, fontSize = 30.sp, lineHeight = 34.sp), textAlign = TextAlign.Center, onTextLayout = audit)
                ChestBox(opened)
                Column(
                    Modifier.graphicsLayer { alpha = frame.cards[0]; scaleX = frame.titleScale; scaleY = frame.titleScale },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ChestItemArt(item, 96.dp)
                    Text(chestItemName(item), style = ChessTier.type.action.copy(fontSize = 18.sp), color = colors.ink, textAlign = TextAlign.Center, onTextLayout = audit)
                    Text(rarityLabel(item.rarity).uppercase(), style = ChessTier.type.plate, color = rarityColor(item.rarity, colors.ink, colors.accent, colors.good))
                    if (opening.duplicate) Text(stringResource(Res.string.chest_duplicate, opening.xp), style = ChessTier.type.speech.copy(fontSize = 14.sp), color = colors.support, textAlign = TextAlign.Center, onTextLayout = audit)
                    else Text(stringResource(Res.string.chest_new).uppercase(), Modifier.testTag(CHEST_NEW_TAG), style = ChessTier.type.plate, color = colors.good)
                }
                Box(Modifier.padding(top = 8.dp)) { DsButton(stringResource(Res.string.chest_continue), onContinue, Modifier.fillMaxWidth().testTag(CHEST_CONTINUE_TAG), primary = true) }
            }
        }
    }
}

/** Seção "Do baú" da aba Colecionáveis: o que já saiu, com "NOVO" no que ainda não foi visto; tocar no item tira a marca. */
@Composable
fun ChestCollection(owned: Set<String>, fresh: Set<String>, onSeen: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val mine = ChestCatalog.items.filter { it.id in owned }
    Column(modifier.fillMaxWidth().testTag(CHEST_COLLECTION_TAG), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.chest_collection_title), style = ChessTier.type.plate, color = colors.ink)
            Text(stringResource(Res.string.chest_collection_count, mine.size, ChestCatalog.items.size), style = ChessTier.type.plate, color = colors.ink)
        }
        if (mine.isEmpty()) Text(stringResource(Res.string.chest_collection_empty), style = ChessTier.type.speech.copy(fontSize = 14.sp), color = colors.support)
        mine.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { item -> ChestCard(item, item.id in fresh, { onSeen(item.id) }, Modifier.weight(1f)) }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ChestCard(item: ChestItem, isNew: Boolean, onSeen: () -> Unit, modifier: Modifier) {
    val colors = ChessTier.colors
    Column(
        modifier.heightIn(min = 120.dp).background(colors.bubble).border(1.dp, colors.ink).clickable(onClick = onSeen).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        if (isNew) Text(stringResource(Res.string.chest_new).uppercase(), Modifier.testTag(CHEST_NEW_TAG).background(colors.good).padding(horizontal = 6.dp, vertical = 2.dp), style = ChessTier.type.plate.copy(fontSize = 10.sp), color = colors.background)
        ChestItemArt(item, 64.dp)
        Text(chestItemName(item), style = ChessTier.type.action.copy(fontSize = 13.sp), color = colors.ink, textAlign = TextAlign.Center)
        Text(rarityLabel(item.rarity).uppercase(), style = ChessTier.type.plate.copy(fontSize = 10.sp), color = rarityColor(item.rarity, colors.ink, colors.accent, colors.good))
    }
}

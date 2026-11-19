package app.chesstier.ui.badge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.badge.TutorBoardEntry
import app.chesstier.badge.tutorBoardEntries
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.CommonBoards
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.OpponentBoard
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.tutor_boards_count
import app.chesstier.resources.tutor_boards_floor
import app.chesstier.resources.tutor_boards_footer
import app.chesstier.resources.tutor_boards_in_use
import app.chesstier.resources.tutor_boards_lock_desc
import app.chesstier.resources.tutor_boards_locked
import app.chesstier.resources.tutor_boards_plate
import app.chesstier.resources.tutor_boards_subtitle
import app.chesstier.resources.tutor_boards_title
import app.chesstier.resources.tutor_boards_use
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.rememberBoardStyle
import org.jetbrains.compose.resources.stringResource

private const val SAMPLE_COLUMNS = 2
private val SAMPLE = listOf('K', 'q', 'N', 'p')

/**
 * Colecionáveis > Tabuleiros (#495): the 12 tutor boards, won by beating each tutor. Locked ones show a padlock,
 * unlocked ones a preview and "Usar"; the one in use is marked. The common sets live only in Ajustes.
 */
@Composable
fun TutorBoardsScreen(journey: JourneyProgress, preference: BoardPreference, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val selected by preference.tutorChanges.collectAsState()
    val entries = tutorBoardEntries(journey, selected)
    TutorBoardsContent(entries, onUse = { preference.selectTutor(it, entries.filter { e -> e.unlocked }.map { e -> e.opponentId }) }, onBack = onBack, modifier = modifier)
}

@Composable
internal fun TutorBoardsContent(entries: List<TutorBoardEntry>, onUse: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("‹", style = ChessTier.type.characterName.copy(fontSize = 28.sp), color = colors.ink, modifier = Modifier.clickable(onClick = onBack).padding(horizontal = 8.dp))
            Text(stringResource(Res.string.tutor_boards_plate), style = ChessTier.type.plate, color = colors.support)
        }
        Text(stringResource(Res.string.tutor_boards_title), style = ChessTier.type.characterName.copy(fontSize = 32.sp), color = colors.ink)
        Text(stringResource(Res.string.tutor_boards_subtitle), style = ChessTier.type.speech, color = colors.support)
        Text(stringResource(Res.string.tutor_boards_count, entries.count { it.unlocked }, entries.size), style = ChessTier.type.plate, color = colors.ink)
        entries.chunked(SAMPLE_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { TutorBoardCard(it, onUse, Modifier.weight(1f)) }
                repeat(SAMPLE_COLUMNS - row.size) { Box(Modifier.weight(1f)) }
            }
        }
        Text(stringResource(Res.string.tutor_boards_footer), style = ChessTier.type.speech.copy(fontSize = 14.sp), color = colors.support)
    }
}

@Composable
private fun TutorBoardCard(entry: TutorBoardEntry, onUse: (String) -> Unit, modifier: Modifier) {
    val colors = ChessTier.colors
    val name = Roster.byId(entry.opponentId)?.name.orEmpty()
    val frame = when {
        !entry.unlocked -> Modifier.dashedFrame()
        entry.inUse -> Modifier.background(colors.bubble).border(3.dp, colors.ink)
        else -> Modifier.background(colors.bubble).hairline(colors.ink)
    }
    Column(modifier.then(frame).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.tutor_boards_floor, entry.floor), style = ChessTier.type.plate.copy(fontSize = 10.sp), color = colors.ink)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val preview = Modifier.size(PREVIEW_SIZE)
            if (entry.unlocked && entry.hasPalette) BoardPreview(name, entry.opponentId, preview)
            else Silhouette(locked = !entry.unlocked, modifier = preview)
        }
        Text(name, style = ChessTier.type.characterName.copy(fontSize = 20.sp), color = if (entry.unlocked) colors.ink else colors.support)
        when {
            !entry.unlocked -> Text(stringResource(Res.string.tutor_boards_locked, name), style = ChessTier.type.speech.copy(fontSize = 12.sp, lineHeight = 16.sp), color = colors.support)
            entry.inUse -> ChessButton(stringResource(Res.string.tutor_boards_in_use), ButtonKind.Secondary, onClick = {}, modifier = Modifier.fillMaxWidth(), horizontalPadding = 8.dp)
            else -> ChessButton(stringResource(Res.string.tutor_boards_use), ButtonKind.Primary, onClick = { onUse(entry.opponentId) }, modifier = Modifier.fillMaxWidth(), horizontalPadding = 8.dp)
        }
    }
}

private val PREVIEW_SIZE = 88.dp

/** 2×2 sample in the tutor's own square colors; pieces are the Clássico set until each tutor's art lands. */
@Composable
private fun BoardPreview(name: String, opponentId: String, modifier: Modifier) {
    val tutor = checkNotNull(Roster.byId(opponentId)) { "unknown opponent $opponentId" }
    val board = OpponentBoard(CommonBoards.of(CommonBoardSet.CLASSICO).pieces, OpponentBoards.forOpponent(tutor).skin)
    val style = rememberBoardStyle(board)
    Canvas(modifier.aspectRatio(1f).hairline(ChessTier.colors.ink).semantics { contentDescription = name }) {
        val cell = Size(size.width / SAMPLE_COLUMNS, size.height / SAMPLE_COLUMNS)
        SAMPLE.forEachIndexed { i, piece ->
            val rect = Rect(Offset(cell.width * (i % SAMPLE_COLUMNS), cell.height * (i / SAMPLE_COLUMNS)), cell)
            drawRect(if ((i % SAMPLE_COLUMNS + i / SAMPLE_COLUMNS) % 2 == 0) style.board.light else style.board.dark, rect.topLeft, cell)
            style.pieces.draw(this, piece, rect)
        }
    }
}

/** Grey placeholder square: with a padlock while locked, bare when unlocked but without palette yet. */
@Composable
private fun Silhouette(locked: Boolean, modifier: Modifier) {
    val colors = ChessTier.colors
    val description = stringResource(Res.string.tutor_boards_lock_desc)
    val ink = colors.ink
    Canvas(modifier.aspectRatio(1f).background(colors.support.copy(alpha = 0.18f)).semantics { if (locked) contentDescription = description }) {
        if (!locked) return@Canvas
        val body = Size(size.width * 0.26f, size.height * 0.2f)
        val topLeft = Offset((size.width - body.width) / 2, size.height * 0.5f)
        val stroke = size.width * 0.045f
        drawArc(ink, 180f, 180f, false, Offset(topLeft.x + body.width * 0.18f, topLeft.y - body.height * 0.75f), Size(body.width * 0.64f, body.height * 1.1f), style = Stroke(stroke))
        drawRoundRect(ink, topLeft, body, CornerRadius(stroke))
    }
}

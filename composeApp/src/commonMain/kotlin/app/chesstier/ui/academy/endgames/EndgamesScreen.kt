package app.chesstier.ui.academy.endgames

import app.chesstier.academy.TutorBands
import app.chesstier.academy.eloSpanText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.endgames.EndgameCatalog
import app.chesstier.academy.endgames.EndgameGroup
import app.chesstier.academy.endgames.EndgameLesson
import app.chesstier.resources.Res
import app.chesstier.resources.academy_endgames_done_mark
import app.chesstier.resources.academy_endgames_eyebrow
import app.chesstier.resources.academy_endgames_group_basic_mates
import app.chesstier.resources.academy_endgames_group_minor_pieces
import app.chesstier.resources.academy_endgames_group_pawns
import app.chesstier.resources.academy_endgames_group_queen
import app.chesstier.resources.academy_endgames_group_rook
import app.chesstier.resources.academy_endgames_play_body
import app.chesstier.resources.academy_endgames_play_title
import app.chesstier.resources.academy_endgames_subtitle
import app.chesstier.resources.academy_endgames_title
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.flatShadow
import app.chesstier.ui.hairline
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal fun groupTitle(group: EndgameGroup): StringResource = when (group) {
    EndgameGroup.BASIC_MATES -> Res.string.academy_endgames_group_basic_mates
    EndgameGroup.PAWNS -> Res.string.academy_endgames_group_pawns
    EndgameGroup.ROOK -> Res.string.academy_endgames_group_rook
    EndgameGroup.MINOR_PIECES -> Res.string.academy_endgames_group_minor_pieces
    EndgameGroup.QUEEN -> Res.string.academy_endgames_group_queen
}

/** Groups open at first, as in the design (6f): the first three. */
private val openAtFirst = setOf(EndgameGroup.BASIC_MATES, EndgameGroup.PAWNS, EndgameGroup.ROOK)

/** Finais (6f): groups of lessons by level, and the entry to play against the engine. */
@Composable
fun EndgamesScreen(done: Set<String>, onOpen: (EndgameLesson) -> Unit, onPlay: () -> Unit) {
    val colors = ChessTier.colors
    val open = remember { mutableStateMapOf<EndgameGroup, Boolean>().apply { EndgameGroup.entries.forEach { put(it, it in openAtFirst) } } }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
            Text(stringResource(Res.string.academy_endgames_eyebrow), style = ChessTier.type.plate.copy(color = colors.support))
            Text(stringResource(Res.string.academy_endgames_title), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 38.sp, lineHeight = 42.sp))
            Text(stringResource(Res.string.academy_endgames_subtitle), style = ChessTier.type.speech.copy(color = colors.support))
        }
        EndgameGroup.entries.forEach { group ->
            val isOpen = open.getValue(group)
            GroupHeader(stringResource(groupTitle(group)), isOpen) { open[group] = !isOpen }
            if (isOpen) EndgameCatalog.inGroup(group).forEach { LessonRow(it, it.id in done) { onOpen(it) } }
        }
        PlayCard(onPlay)
    }
}

@Composable
private fun GroupHeader(title: String, open: Boolean, onToggle: () -> Unit) {
    val colors = ChessTier.colors
    Row(
        Modifier.fillMaxWidth().background(colors.bubble).hairline(colors.ink, 2.dp)
            .clickable(role = Role.Button, onClick = onToggle).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = ChessTier.type.action.copy(color = colors.ink), modifier = Modifier.weight(1f))
        LineIcon(LineIconKind.Next, colors.ink, size = 18.dp, modifier = Modifier.rotate(if (open) 90f else 0f))
    }
}

@Composable
private fun LessonRow(lesson: EndgameLesson, done: Boolean, onClick: () -> Unit) {
    val colors = ChessTier.colors
    Row(
        Modifier.fillMaxWidth().background(colors.bubble).hairline(colors.ink)
            .clickable(role = Role.Button, onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val packId = app.chesstier.training.session.TrainingThemes.packFor(app.chesstier.training.session.TrainingTrack.ENDGAMES, lesson.id)
            val book = app.chesstier.academy.training.LocalAcademyMastery.current?.book?.collectAsState()?.value
            val entry = if (packId != null && book != null) book.of(ENDGAMES_TRACK, packId) else null
            // AC-ACA-26: with the mastery seal on the row, "Concluído" is redundant: only the Elo band stays (the title keeps its width).
            val sealed = entry != null && entry.mastery != app.chesstier.academy.mastery.Mastery.NONE
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(lessonTitle.getValue(lesson.id)), style = ChessTier.type.action.copy(color = colors.ink), modifier = Modifier.weight(1f))
                val span = eloSpanText(TutorBands.eloSpan(lesson.level.number..lesson.level.number))
                val tag = if (done && !sealed) "$span · ${stringResource(Res.string.academy_endgames_done_mark)}" else span
                Text(tag, style = ChessTier.type.plate.copy(color = colors.ink))
            }
            Text(stringResource(lessonIdea.getValue(lesson.id)), style = ChessTier.type.speech.copy(color = colors.support))
            // AC-ACA-21: stars and medal of this ending's training ("Treinar o final"), once it was finished at least once.
            if (entry != null) app.chesstier.academy.training.MasteryMark(entry)
        }
        LineIcon(LineIconKind.Next, colors.ink, size = 18.dp)
    }
}

@Composable
private fun PlayCard(onClick: () -> Unit) {
    val colors = ChessTier.colors
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, end = 5.dp, bottom = 5.dp).flatShadow(colors.ink, 5.dp).background(colors.bubble).hairline(colors.ink, 2.dp)
            .clickable(role = Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.academy_endgames_play_title), style = ChessTier.type.action.copy(color = colors.ink))
            Text(stringResource(Res.string.academy_endgames_play_body), style = ChessTier.type.speech.copy(color = colors.support))
        }
        LineIcon(LineIconKind.Next, colors.ink, size = 18.dp)
    }
}

/** Track of the endings in the training packs and in the mastery book: the same word [EndgamesRoute] trains with. */
internal const val ENDGAMES_TRACK = "endgames"

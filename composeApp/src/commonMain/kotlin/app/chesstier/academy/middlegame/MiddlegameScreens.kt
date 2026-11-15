package app.chesstier.academy.middlegame

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.resources.Res
import app.chesstier.resources.academy_middlegame_done
import app.chesstier.resources.academy_middlegame_level_range
import app.chesstier.resources.academy_middlegame_level_single
import app.chesstier.resources.academy_middlegame_progress
import app.chesstier.resources.academy_middlegame_question
import app.chesstier.resources.academy_middlegame_right
import app.chesstier.resources.academy_middlegame_section_fundamentals_summary
import app.chesstier.resources.academy_middlegame_section_fundamentals_title
import app.chesstier.resources.academy_middlegame_section_imbalances_summary
import app.chesstier.resources.academy_middlegame_section_imbalances_title
import app.chesstier.resources.academy_middlegame_section_pawn_structures_summary
import app.chesstier.resources.academy_middlegame_section_pawn_structures_title
import app.chesstier.resources.academy_middlegame_section_planning_calculation_summary
import app.chesstier.resources.academy_middlegame_section_planning_calculation_title
import app.chesstier.resources.academy_middlegame_subtitle
import app.chesstier.resources.academy_middlegame_title
import app.chesstier.resources.academy_middlegame_top
import app.chesstier.resources.academy_middlegame_wrong
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val MiddlegameSection.title: StringResource
    get() = when (this) {
        MiddlegameSection.Fundamentals -> Res.string.academy_middlegame_section_fundamentals_title
        MiddlegameSection.Imbalances -> Res.string.academy_middlegame_section_imbalances_title
        MiddlegameSection.PawnStructures -> Res.string.academy_middlegame_section_pawn_structures_title
        MiddlegameSection.PlanningCalculation -> Res.string.academy_middlegame_section_planning_calculation_title
    }

private val MiddlegameSection.summary: StringResource
    get() = when (this) {
        MiddlegameSection.Fundamentals -> Res.string.academy_middlegame_section_fundamentals_summary
        MiddlegameSection.Imbalances -> Res.string.academy_middlegame_section_imbalances_summary
        MiddlegameSection.PawnStructures -> Res.string.academy_middlegame_section_pawn_structures_summary
        MiddlegameSection.PlanningCalculation -> Res.string.academy_middlegame_section_planning_calculation_summary
    }

/** Screen 6g: the four sections as simple cards with level range and progress. */
@Composable
fun MiddlegameScreen(
    progress: MiddlegameProgressStore,
    onOpenSection: (MiddlegameSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(Res.string.academy_middlegame_top), style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support))
        Text(stringResource(Res.string.academy_middlegame_title), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(Res.string.academy_middlegame_subtitle), style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support))
        MiddlegameSection.entries.forEach { section ->
            SectionCard(section, done = progress.doneIn(section), total = MiddlegameCatalog.bySection(section).size) { onOpenSection(section) }
        }
    }
}

@Composable
private fun SectionCard(section: MiddlegameSection, done: Int, total: Int, onClick: () -> Unit) {
    val ink = ChessTier.colors.ink
    val shadow = 5.dp
    Column(
        Modifier.fillMaxWidth()
            .drawBehind { drawRect(ink, topLeft = Offset(shadow.toPx(), shadow.toPx()), size = size) }
            .background(ChessTier.colors.background)
            .border(HAIRLINE_WIDTH, ink)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(section.title), style = MaterialTheme.typography.titleLarge)
            Text(levels(section), style = MaterialTheme.typography.labelMedium)
        }
        Text(stringResource(section.summary), style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support))
        Box(Modifier.fillMaxWidth().height(8.dp).border(HAIRLINE_WIDTH, ink)) {
            if (total > 0 && done > 0) Box(Modifier.fillMaxWidth(done.toFloat() / total).height(8.dp).background(ink))
        }
        Text(stringResource(Res.string.academy_middlegame_progress, done, total), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun levels(section: MiddlegameSection): String =
    if (section.levelFrom == section.levelTo) stringResource(Res.string.academy_middlegame_level_single, section.levelFrom)
    else stringResource(Res.string.academy_middlegame_level_range, section.levelFrom, section.levelTo)

/** Outcome of picking [choice]; only the right option finishes the lesson. */
internal fun isRight(lesson: MiddlegameLesson, choice: Int): Boolean = choice == lesson.correctOption

/** One lesson: position, "qual é o plano?" with three options, then the explanation. */
@Composable
fun MiddlegameLessonScreen(
    lesson: MiddlegameLesson,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val texts = MiddlegameTexts.of(lesson.id) ?: return
    var choice by remember(lesson.id) { mutableStateOf<Int?>(null) }
    val game = remember(lesson.fen) { ChessGame.fromFen(lesson.fen) }
    val whiteToMove = lesson.fen.split(" ").getOrNull(1) != "b"
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(lesson.section.title), style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support))
        Text(stringResource(texts.title), style = MaterialTheme.typography.headlineMedium)
        ChessBoardView(
            placement = game.fen().substringBefore(' '),
            userColor = if (whiteToMove) PlayerColor.WHITE else PlayerColor.BLACK,
            orientation = null,
            highlight = null,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(texts.intro), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(Res.string.academy_middlegame_question), style = MaterialTheme.typography.titleMedium)
        texts.options.forEachIndexed { i, option ->
            OptionRow(stringResource(option), selected = choice == i) { choice = i }
        }
        choice?.let { picked ->
            val right = isRight(lesson, picked)
            Text(
                stringResource(if (right) Res.string.academy_middlegame_right else Res.string.academy_middlegame_wrong),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(texts.explanation), style = MaterialTheme.typography.bodyMedium)
            if (right) ChessButton(stringResource(Res.string.academy_middlegame_done), ButtonKind.Primary, onFinished, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun OptionRow(text: String, selected: Boolean, onClick: () -> Unit) {
    val ink = ChessTier.colors.ink
    Box(
        Modifier.fillMaxWidth()
            .background(if (selected) ChessTier.colors.bubble else ChessTier.colors.background)
            .border(if (selected) HAIRLINE_WIDTH else 1.dp, if (selected) ink else ChessTier.colors.support)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
    ) { Text(text, style = MaterialTheme.typography.bodyMedium) }
}

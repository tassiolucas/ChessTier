package app.chesstier.academy.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.resources.Res
import app.chesstier.resources.academy_learn_chapter_pick_cd
import app.chesstier.resources.academy_learn_chapter_row
import app.chesstier.resources.academy_learn_chapters
import app.chesstier.resources.academy_learn_less
import app.chesstier.resources.academy_learn_medal_bronze
import app.chesstier.resources.academy_learn_medal_gold
import app.chesstier.resources.academy_learn_medal_none
import app.chesstier.resources.academy_learn_medal_silver
import app.chesstier.resources.academy_learn_more
import app.chesstier.resources.academy_learn_quiz_black
import app.chesstier.resources.academy_learn_quiz_option_cd
import app.chesstier.resources.academy_learn_quiz_right
import app.chesstier.resources.academy_learn_quiz_white
import app.chesstier.resources.academy_learn_quiz_wrong
import app.chesstier.resources.academy_learn_why_label
import app.chesstier.resources.academy_training_plan
import app.chesstier.resources.academy_training_reply
import app.chesstier.training.learn.ChapterBook
import app.chesstier.training.learn.Medal
import app.chesstier.training.session.Learned
import app.chesstier.ui.ChessTier
import app.chesstier.ui.bad
import app.chesstier.ui.good
import app.chesstier.ui.lessons.StarsRow
import org.jetbrains.compose.resources.stringResource

/**
 * What the Academy training needs from the account: the best stars per chapter and the two payments (AC-ACA-22, AC-ACA-23).
 * App provides the facade's; previews and tests get a local in-memory one.
 */
class AcademyLearning(
    val chapters: ChapterBook,
    val onChapterFinished: (packId: String, chapter: Int, stars: Int) -> Unit,
    val onPlanQuizRight: () -> Unit = {},
) {
    companion object {
        fun local(): AcademyLearning {
            val book = ChapterBook(InMemoryKeyValueStore())
            return AcademyLearning(book, { id, chapter, stars -> book.record(id, chapter, stars) })
        }
    }
}

val LocalAcademyLearning = staticCompositionLocalOf<AcademyLearning?> { null }

/** One line of the chapter list: lances [from]+1 a [from]+[count], with the best stars so far (0 = not played). */
data class ChapterRow(val number: Int, val from: Int, val count: Int, val stars: Int)

/**
 * The move just played, explained after it (AC-ACA-21): the why in one line, "ver mais" for the rest, and the quick plan question
 * before the plan is shown (AC-ACA-22). Plain text only: no animation, so Reduzir movimento has nothing to remove.
 */
@Composable
internal fun LearnedCard(learned: Learned, white: Boolean, onAnswer: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable(learned.why.san) { mutableStateOf(false) }
    val quiz = learned.quiz
    HardCard(modifier.fillMaxWidth().testTag("learned-card")) {
        Overline(stringResource(Res.string.academy_learn_why_label))
        BodyText(if (expanded) learned.why.why else learned.line.text, modifier = Modifier.testTag("learned-why"))
        if (quiz != null && quiz.open) {
            Divider()
            Overline(stringResource(if (white) Res.string.academy_learn_quiz_white else Res.string.academy_learn_quiz_black))
            quiz.options.forEachIndexed { i, text ->
                val cd = stringResource(Res.string.academy_learn_quiz_option_cd, i + 1, text)
                // A plan is a sentence: the option wraps (a one-line button would cut it) and keeps a 48dp touch target.
                Box(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).background(ChessTier.colors.bubble).border(2.dp, ChessTier.colors.ink)
                        .clickable(role = Role.Button) { onAnswer(i) }.padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("quiz-option-$i").semantics { contentDescription = cd },
                    contentAlignment = Alignment.CenterStart,
                ) { BodyText(text, size = 15, modifier = Modifier.clearAndSetSemantics {}) }
            }
        } else if (quiz != null) {
            Divider()
            Overline(
                stringResource(if (quiz.right) Res.string.academy_learn_quiz_right else Res.string.academy_learn_quiz_wrong),
                color = if (quiz.right) ChessTier.colors.good else ChessTier.colors.bad,
            )
            BodyText(quiz.options[quiz.correct], size = 15, modifier = Modifier.testTag("learned-plan"))
        }
        if (expanded) {
            // With a question the plan comes through the answer; without one it waits behind "ver mais".
            if (quiz == null && !learned.why.plan.isNullOrBlank()) { Overline(stringResource(Res.string.academy_training_plan)); BodyText(learned.why.plan.orEmpty(), size = 15, modifier = Modifier.testTag("learned-plan")) }
            learned.why.reply?.takeIf { it.isNotBlank() }?.let { Overline(stringResource(Res.string.academy_training_reply)); BodyText(it, size = 15) }
            if (learned.why.tags.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { learned.why.tags.take(2).forEach { ConceptChip(it.replaceFirstChar { c -> c.uppercase() }) } }
        }
        if (learned.hasMore) SeeMore(expanded) { expanded = !expanded }
    }
}

@Composable
internal fun SeeMore(expanded: Boolean, onToggle: () -> Unit) {
    val label = stringResource(if (expanded) Res.string.academy_learn_less else Res.string.academy_learn_more)
    androidx.compose.material3.Text(
        label,
        Modifier.defaultMinSize(minHeight = 48.dp).fillMaxWidth().clickable(role = Role.Button, onClick = onToggle).padding(top = 12.dp).testTag("see-more"),
        style = ChessTier.type.action.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = ChessTier.colors.accent,
    )
}

/** The chapters of an opening with their stars and the mastery medal (AC-ACA-23, AC-ACA-24). Tapping a row trains that chapter. */
@Composable
internal fun ChaptersCard(rows: List<ChapterRow>, current: Int, medal: Medal?, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    HardCard(modifier.fillMaxWidth().testTag("chapters-card")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Overline(stringResource(Res.string.academy_learn_chapters))
            Overline(stringResource(medalLabel(medal)), color = if (medal == null) ChessTier.colors.support else ChessTier.colors.accent, modifier = Modifier.testTag("medal"))
        }
        rows.forEach { row ->
            val label = stringResource(Res.string.academy_learn_chapter_row, row.number, row.from + 1, row.from + row.count)
            val cd = stringResource(Res.string.academy_learn_chapter_pick_cd, row.number)
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).clickable(role = Role.Button) { onPick(row.number) }
                    .semantics { contentDescription = cd }.testTag("chapter-${row.number}"),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                BodyText(label, size = 15, modifier = Modifier.weight(1f), color = if (row.number == current) ChessTier.colors.accent else ChessTier.colors.ink)
                StarsRow(row.stars, size = 18.sp)
            }
        }
    }
}

private fun medalLabel(medal: Medal?) = when (medal) {
    null -> Res.string.academy_learn_medal_none
    Medal.BRONZE -> Res.string.academy_learn_medal_bronze
    Medal.SILVER -> Res.string.academy_learn_medal_silver
    Medal.GOLD -> Res.string.academy_learn_medal_gold
}

package app.chesstier.academy.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.chesstier.academy.mastery.Mastery
import app.chesstier.academy.mastery.MasteryBook
import app.chesstier.academy.mastery.MasteryEntry
import app.chesstier.academy.mastery.MasteryGoal
import app.chesstier.academy.mastery.MasteryUpdate
import app.chesstier.academy.mastery.TrainingResult
import app.chesstier.resources.*
import app.chesstier.ui.ChessTier
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Stars and medals of the Academy trainings that have no chapters (AC-ACA-26): the book the lists draw and where a finished
 * training is recorded. Provided by App; null in isolated previews and tests, where a training ends without stars.
 * [record] gives null where nothing is saved (Dev Mode).
 */
class AcademyMasteryEnv(
    val book: StateFlow<MasteryBook>,
    val record: (track: String, id: String, result: TrainingResult) -> MasteryUpdate?,
)

val LocalAcademyMastery = staticCompositionLocalOf<AcademyMasteryEnv?> { null }

const val MASTERY_MARK_TAG = "mastery-mark"

/** Name of a medal, worded as the chapters' "Domínio" plate (AC-ACA-24); [Mastery.NONE] has none and is never drawn. */
private fun masteryName(mastery: Mastery): StringResource = when (mastery) {
    Mastery.NONE -> Res.string.academy_learn_medal_none
    Mastery.BRONZE -> Res.string.academy_learn_medal_bronze
    Mastery.SILVER -> Res.string.academy_learn_medal_silver
    Mastery.GOLD -> Res.string.academy_learn_medal_gold
}

/** The one line that says what the next medal asks for. */
fun masteryGoalText(goal: MasteryGoal): StringResource = when (goal) {
    MasteryGoal.FINISH_ONCE -> Res.string.academy_mastery_goal_finish
    MasteryGoal.CLEAN_RUN -> Res.string.academy_mastery_goal_clean
    MasteryGoal.CLEAN_RUN_ANOTHER_DAY -> Res.string.academy_mastery_goal_another_day
    MasteryGoal.MASTERED -> Res.string.academy_mastery_goal_mastered
}

/** What the stars of a finished run were given for. */
fun starsReasonText(stars: Int): StringResource = when (stars) {
    3 -> Res.string.academy_training_stars_3
    2 -> Res.string.academy_training_stars_2
    else -> Res.string.academy_training_stars_1
}

/**
 * The medal as the same plate the chapters of an opening use (support colour, filled, named in words and never by color alone).
 * Nothing is drawn before the first finished training.
 */
@Composable
fun MedalChip(mastery: Mastery, modifier: Modifier = Modifier) {
    if (mastery == Mastery.NONE) return
    ConceptChip(stringResource(masteryName(mastery)).uppercase(), modifier, color = ChessTier.colors.support, filled = true)
}

/**
 * Stars and medal of a training on its row of a list, with the squares of the chapters' list; nothing before the first finished
 * training, so a new list looks as it did.
 */
@Composable
fun MasteryMark(entry: MasteryEntry, modifier: Modifier = Modifier) {
    if (entry.mastery == Mastery.NONE) return
    Row(modifier.testTag(MASTERY_MARK_TAG), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StarSquares(entry.stars)
        MedalChip(entry.mastery)
    }
}

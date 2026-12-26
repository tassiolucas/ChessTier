package app.chesstier.ui.lessons

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.chesstier.academy.TopicReason
import app.chesstier.academy.TouchedSelection
import app.chesstier.academy.TouchedTopic
import app.chesstier.navigation.Destination
import app.chesstier.resources.*
import app.chesstier.ui.ChessTier
import org.jetbrains.compose.resources.stringResource

internal const val TOUCHED_TOPICS_TAG = "touched-topics"
internal const val TOUCHED_MORE_TAG = "touched-topics-more"
internal fun topicRowTag(topic: TouchedTopic) = "touched-topic:${topic.key}"

/**
 * Treino livre: the subjects the player already touched and does not master, one row each, in the same row the theme list uses.
 * Up to [app.chesstier.academy.TouchedTopics.SHOWN] show; a row says how many more there are and opens them (never cut silently).
 */
@Composable
fun TouchedTopicsSection(selection: TouchedSelection, onOpen: (Destination.FullScreen) -> Unit, modifier: Modifier = Modifier) {
    if (selection.isEmpty) return
    val colors = ChessTier.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rows = if (expanded) selection.all else selection.shown
    Column(modifier.fillMaxWidth().testTag(TOUCHED_TOPICS_TAG), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.touched_topics_title), style = MaterialTheme.typography.titleMedium.copy(color = colors.ink))
        for (topic in rows) {
            Row(
                Modifier.fillMaxWidth().testTag(topicRowTag(topic)).border(1.dp, colors.ink.copy(alpha = 0.2f))
                    .clickable { onOpen(topic.destination) }.padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(topicName(topic), color = colors.ink, style = MaterialTheme.typography.titleSmall)
                    Text(topicReason(topic.reason), color = colors.support, style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(Res.string.touched_topic_open), color = colors.ink, style = MaterialTheme.typography.titleSmall)
            }
        }
        if (selection.rest.isNotEmpty()) {
            val label = when {
                expanded -> stringResource(Res.string.touched_topics_less)
                selection.rest.size == 1 -> stringResource(Res.string.touched_topics_more_one)
                else -> stringResource(Res.string.touched_topics_more_many, selection.rest.size)
            }
            Row(
                Modifier.fillMaxWidth().testTag(TOUCHED_MORE_TAG).border(1.dp, colors.ink.copy(alpha = 0.2f))
                    .clickable { expanded = !expanded }.padding(horizontal = 12.dp, vertical = 14.dp),
            ) { Text(label, color = colors.ink, style = MaterialTheme.typography.titleSmall) }
        }
    }
}

/** The subject as the Academia names it: the theme, lesson or opening title it already has, else the name the source gave. */
@Composable
internal fun topicName(topic: TouchedTopic): String {
    val d = topic.destination
    val id = when {
        topic.themeKey != null -> "academy_tactics_theme_${topic.themeKey}_name"
        d is Destination.AcademyArea && d.itemId != null -> "academy_${d.areaId}_${d.itemId!!.replace('-', '_')}_title"
        else -> null
    }
    return id?.let { Res.allStringResources[it] }?.let { stringResource(it) } ?: topic.title
}

@Composable
private fun topicReason(reason: TopicReason): String = when (reason) {
    is TopicReason.KnowledgeUse ->
        stringResource(if (reason.avoiding) Res.string.touched_topic_avoid else Res.string.touched_topic_use, reason.done, reason.needed)
    TopicReason.KnowledgePresented -> stringResource(Res.string.touched_topic_presented)
    TopicReason.KnowledgePracticing -> stringResource(Res.string.touched_topic_practicing)
    is TopicReason.PlayedInGames -> stringResource(Res.string.academy_history_played, reason.count, reason.window)
    is TopicReason.ChaptersDone -> stringResource(Res.string.touched_topic_chapters, reason.done, reason.total)
    TopicReason.ChaptersNeedStars -> stringResource(Res.string.touched_topic_stars)
    TopicReason.Started -> stringResource(Res.string.touched_topic_started)
}

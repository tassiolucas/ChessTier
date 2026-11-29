package app.chesstier.ui.badge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.badge.VideoEntry
import app.chesstier.badge.VideoLockHint
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.tutor_videos_coming_soon
import app.chesstier.resources.tutor_videos_count
import app.chesstier.resources.tutor_videos_floor
import app.chesstier.resources.tutor_videos_lock_desc
import app.chesstier.resources.tutor_videos_locked
import app.chesstier.resources.tutor_videos_plate
import app.chesstier.resources.tutor_videos_subtitle
import app.chesstier.resources.tutor_videos_thumb_desc
import app.chesstier.resources.collectibles_videos_title
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline
import org.jetbrains.compose.resources.stringResource

private const val COLUMNS = 2

/**
 * Colecionáveis > Vídeos (#532, AC-TAB-07): one card per tutor, same pattern as Tabuleiros. A released film shows its
 * thumbnail and plays full screen on tap; a locked one shows a padlock and "Libere vencendo X".
 */
@Composable
internal fun TutorVideosContent(entries: List<VideoEntry>, onPlay: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("‹", style = ChessTier.type.characterName.copy(fontSize = 28.sp), color = colors.ink,
                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clickable(role = Role.Button, onClick = onBack).wrapContentSize(Alignment.Center))
            Text(stringResource(Res.string.tutor_videos_plate), style = ChessTier.type.plate, color = colors.support)
        }
        Text(stringResource(Res.string.collectibles_videos_title), style = ChessTier.type.characterName.copy(fontSize = 32.sp), color = colors.ink)
        Text(stringResource(Res.string.tutor_videos_subtitle), style = ChessTier.type.speech, color = colors.support)
        Text(stringResource(Res.string.tutor_videos_count, entries.count { it.unlocked }, entries.size), style = ChessTier.type.plate, color = colors.ink)
        entries.chunked(COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { VideoCard(it, onPlay, Modifier.weight(1f)) }
                repeat(COLUMNS - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun VideoCard(entry: VideoEntry, onPlay: (String) -> Unit, modifier: Modifier) {
    val colors = ChessTier.colors
    val name = Roster.byId(entry.tutorId)?.name.orEmpty()
    val label = stringResource(Res.string.tutor_videos_thumb_desc, name)
    val frame = if (entry.unlocked) Modifier.background(colors.bubble).hairline(colors.ink) else Modifier.dashedFrame()
    val tap = if (entry.unlocked) Modifier.semantics { contentDescription = label }.clickable(role = Role.Button) { onPlay(entry.tutorId) } else Modifier
    Column(modifier.then(frame).then(tap).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.tutor_videos_floor, entry.floor), style = ChessTier.type.plate.copy(fontSize = 10.sp), color = colors.ink)
        Thumbnail(locked = !entry.unlocked, Modifier.fillMaxWidth())
        Text(name, style = ChessTier.type.characterName.copy(fontSize = 20.sp), color = if (entry.unlocked) colors.ink else colors.support)
        if (!entry.unlocked) {
            val hint = if (entry.lockHint == VideoLockHint.ComingSoon) stringResource(Res.string.tutor_videos_coming_soon)
            else stringResource(Res.string.tutor_videos_locked, name)
            Text(hint, style = ChessTier.type.speech.copy(fontSize = 12.sp, lineHeight = 16.sp), color = colors.support)
        }
    }
}

/** 16:9 still: a play mark when released (the film itself lives only in the R2 pack), a padlock while locked. */
@Composable
private fun Thumbnail(locked: Boolean, modifier: Modifier) {
    val colors = ChessTier.colors
    val ink = colors.ink
    val description = stringResource(Res.string.tutor_videos_lock_desc)
    val base = modifier.aspectRatio(16f / 9f).background(colors.support.copy(alpha = 0.18f))
    Canvas(if (locked) base.semantics { contentDescription = description } else base) {
        val c = Offset(size.width / 2, size.height / 2)
        if (locked) {
            val body = Size(size.height * 0.34f, size.height * 0.28f)
            val topLeft = Offset(c.x - body.width / 2, c.y - body.height * 0.1f)
            val stroke = size.height * 0.06f
            drawArc(ink, 180f, 180f, false, Offset(topLeft.x + body.width * 0.18f, topLeft.y - body.height * 0.75f), Size(body.width * 0.64f, body.height * 1.1f), style = Stroke(stroke))
            drawRoundRect(ink, topLeft, body, CornerRadius(stroke))
        } else {
            val r = size.height * 0.22f
            drawCircle(ink, r, c)
            val tri = Path().apply {
                moveTo(c.x - r * 0.3f, c.y - r * 0.5f); lineTo(c.x + r * 0.55f, c.y); lineTo(c.x - r * 0.3f, c.y + r * 0.5f); close()
            }
            drawPath(tri, colors.bubble)
        }
    }
}

/** Colecionáveis > Vídeos: the tutor presentations, played by the full-screen intro player. */
@Composable
fun TutorVideosScreen(entries: List<VideoEntry>, onPlay: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) =
    TutorVideosContent(entries, onPlay, onBack, modifier)

package app.chesstier.ui.badge

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.chesstier.ui.TutorPlaceholder
import app.chesstier.ui.match.lessonBust
import org.jetbrains.compose.resources.painterResource

/**
 * AC-AUL-39 (#170): o tutor que entrega a insígnia aparece com o retrato (o mesmo busto da partida e das lições; sem arte, o retrato padrão),
 * nas telas da Insígnia. A tag `tutor-portrait-<id>` é o que os testes procuram.
 */
@Composable
internal fun InsigniaTutorPortrait(opponentId: String, tutorName: String, modifier: Modifier = Modifier) {
    Box(modifier.size(INSIGNIA_PORTRAIT_WIDTH, INSIGNIA_PORTRAIT_HEIGHT).testTag("tutor-portrait-$opponentId")) {
        val art = lessonBust(tutorName)
        if (art != null) Image(painterResource(art), contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Fit)
        else TutorPlaceholder(tutorName, Modifier.matchParentSize())
    }
}

private val INSIGNIA_PORTRAIT_WIDTH = 96.dp
private val INSIGNIA_PORTRAIT_HEIGHT = 130.dp

package app.chesstier.academy.openings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.chesstier.chess.BoardOrientation
import app.chesstier.game.PlayerColor
import app.chesstier.journey.EloChange
import app.chesstier.resources.*
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.NightColors
import app.chesstier.ui.PaperButton
import app.chesstier.ui.PaperCard
import org.jetbrains.compose.resources.stringResource

/** How a flashcard of the drill stands: waiting for the answer, answered right (green), answered wrong (red). */
enum class CardStatus { PENDING, GREEN, RED }

/** One card on the table. [serial] changes only when a different card takes the place, so colour changes never re-enter it. */
data class CardFace(val serial: Int, val fen: String, val status: CardStatus, val arrow: Pair<String, String>? = null)

/**
 * A flashcard (#366): the position on a board inside the card, the "faltam N" counter and the feedback message.
 * The card border turns green/red smoothly; when [face] gets another serial the old card leaves sideways and the next one rises in.
 */
@Composable
internal fun FlashcardPile(
    face: CardFace,
    userColor: PlayerColor,
    left: Int,
    message: String,
    interaction: BoardInteraction?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    AnimatedContent(
        targetState = face,
        modifier = modifier.fillMaxWidth(),
        contentKey = { it.serial },
        transitionSpec = {
            (slideInVertically(tween(320)) { it / 6 } + fadeIn(tween(320))) togetherWith
                (slideOutHorizontally(tween(320)) { -it } + fadeOut(tween(260)))
        },
        label = "flashcard",
    ) { shown ->
        val night = ChessTier.colors === NightColors
        val frame by animateColorAsState(
            when (shown.status) {
                CardStatus.GREEN -> DrillFrame.green(night)
                CardStatus.RED -> DrillFrame.red(night)
                CardStatus.PENDING -> ChessTier.colors.line
            },
            tween(220), label = "cardFrame",
        )
        Column(
            Modifier.fillMaxWidth().background(ChessTier.colors.bubble, RoundedCornerShape(20.dp))
                .border(if (shown.status == CardStatus.PENDING) 1.dp else 3.dp, frame, RoundedCornerShape(20.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                if (left == 1) stringResource(Res.string.academy_openings_cards_left_one) else stringResource(Res.string.academy_openings_cards_left, left),
                style = MaterialTheme.typography.labelSmall.copy(color = ChessTier.colors.support),
            )
            ChessBoardView(
                placement = shown.fen.substringBefore(' '), userColor = userColor, orientation = BoardOrientation.Normal, highlight = null,
                hintArrow = shown.arrow, modifier = Modifier.fillMaxWidth().aspectRatio(1f), interaction = interaction,
            )
            Text(message, style = MaterialTheme.typography.bodyLarge.copy(color = if (shown.status == CardStatus.PENDING) ChessTier.colors.ink else frame))
            action?.invoke()
        }
    }
}

/** End of the drill: celebration in the style of the Elo celebration, with how much the Elo went up (#367). */
@Composable
internal fun DrillCelebration(change: EloChange?, review: String, onAgain: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    PaperCard(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(stringResource(Res.string.academy_openings_done_title), style = ChessTier.type.characterName.copy(color = ChessTier.colors.ink))
        if (change != null) {
            Text(stringResource(Res.string.elo_celebration_title, change.delta, change.after), style = ChessTier.type.speech.copy(color = ChessTier.colors.accent))
            if (change.reachedCeiling) Text(stringResource(Res.string.elo_celebration_ceiling), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
        }
        Text(review, style = MaterialTheme.typography.bodyLarge)
        PaperButton(stringResource(Res.string.academy_openings_train_again), onClick = onAgain, primary = true, modifier = Modifier.fillMaxWidth())
        PaperButton(stringResource(Res.string.academy_openings_train_back), onClick = onBack, modifier = Modifier.fillMaxWidth())
    }
}

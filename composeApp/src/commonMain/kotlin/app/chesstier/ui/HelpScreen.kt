package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.chesstier.resources.Res
import app.chesstier.resources.help_academy_title
import app.chesstier.resources.academy_welcome_openings_body
import app.chesstier.resources.academy_welcome_plans_body
import app.chesstier.resources.academy_welcome_how_body
import app.chesstier.resources.academy_welcome_phase_guided
import app.chesstier.resources.academy_welcome_phase_solo
import app.chesstier.resources.academy_welcome_phase_hard
import app.chesstier.resources.academy_welcome_phase_pile
import app.chesstier.resources.academy_welcome_elo_body
import app.chesstier.resources.help_credits_p1
import app.chesstier.resources.help_credits_p2
import app.chesstier.resources.help_credits_p3
import app.chesstier.resources.help_credits_p4
import app.chesstier.resources.help_credits_title
import app.chesstier.resources.help_intro
import app.chesstier.resources.help_menu_row
import app.chesstier.resources.help_principle_1_body
import app.chesstier.resources.help_principle_1_title
import app.chesstier.resources.help_principle_2_body
import app.chesstier.resources.help_principle_2_title
import app.chesstier.resources.help_principle_3_body
import app.chesstier.resources.help_principle_3_title
import app.chesstier.resources.help_principle_4_body
import app.chesstier.resources.help_principle_4_title
import app.chesstier.resources.help_principle_5_body
import app.chesstier.resources.help_principle_5_title
import app.chesstier.resources.help_principle_6_body
import app.chesstier.resources.help_principle_6_title
import app.chesstier.resources.help_sources_p1
import app.chesstier.resources.help_sources_p2
import app.chesstier.resources.help_sources_p3
import app.chesstier.resources.help_sources_p4
import app.chesstier.resources.help_sources_title
import app.chesstier.resources.help_teach_intro
import app.chesstier.resources.help_teach_title
import app.chesstier.resources.help_teach_tone
import app.chesstier.resources.help_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Test tag of the scrolling column of [HelpScreen]. */
const val HELP_SCROLL_TAG = "help-scroll"

/**
 * "Ajuda e documentação" (#695, AC-LAY-15): where the content comes from (Lichess, CC0), the credits, and the six teaching
 * principles of the tutors, in the player's language. Text is ours, in `help_strings.xml`, mirroring FONTES.md, PEDAGOGIA.md and CREDITS.md.
 */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    FullScreenFrame(onBack = onBack) { HelpContent() }
}

@Composable
internal fun HelpContent(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().testTag(HELP_SCROLL_TAG).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Heading(Res.string.help_title, MaterialTheme.typography.headlineMedium)
        Paragraph(Res.string.help_intro)
        HelpSection(Res.string.help_sources_title, listOf(Res.string.help_sources_p1, Res.string.help_sources_p2, Res.string.help_sources_p3, Res.string.help_sources_p4))
        HelpSection(Res.string.help_credits_title, listOf(Res.string.help_credits_p1, Res.string.help_credits_p2, Res.string.help_credits_p3, Res.string.help_credits_p4))
        // AC-ACA-25: the long "Como funciona" of the Academia moved here from the welcome sheet.
        HelpSection(
            Res.string.help_academy_title,
            listOf(
                Res.string.academy_welcome_openings_body, Res.string.academy_welcome_plans_body, Res.string.academy_welcome_how_body,
                Res.string.academy_welcome_phase_guided, Res.string.academy_welcome_phase_solo, Res.string.academy_welcome_phase_hard,
                Res.string.academy_welcome_phase_pile, Res.string.academy_welcome_elo_body,
            ),
        )
        Heading(Res.string.help_teach_title, MaterialTheme.typography.titleLarge)
        Paragraph(Res.string.help_teach_intro)
        PRINCIPLES.forEach { (title, body) ->
            Heading(title, MaterialTheme.typography.titleMedium)
            Paragraph(body)
        }
        Paragraph(Res.string.help_teach_tone)
    }
}

private val PRINCIPLES: List<Pair<StringResource, StringResource>> = listOf(
    Res.string.help_principle_1_title to Res.string.help_principle_1_body,
    Res.string.help_principle_2_title to Res.string.help_principle_2_body,
    Res.string.help_principle_3_title to Res.string.help_principle_3_body,
    Res.string.help_principle_4_title to Res.string.help_principle_4_body,
    Res.string.help_principle_5_title to Res.string.help_principle_5_body,
    Res.string.help_principle_6_title to Res.string.help_principle_6_body,
)

@Composable
private fun HelpSection(title: StringResource, paragraphs: List<StringResource>) {
    Heading(title, MaterialTheme.typography.titleLarge)
    paragraphs.forEach { Paragraph(it) }
}

@Composable
private fun Heading(text: StringResource, style: androidx.compose.ui.text.TextStyle) {
    Text(stringResource(text), style = style, color = ChessTier.colors.ink, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).semantics { heading() })
}

@Composable
private fun Paragraph(text: StringResource) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, color = ChessTier.colors.ink, modifier = Modifier.fillMaxWidth())
}

package app.chesstier.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import app.chesstier.runScreenTest
import androidx.compose.ui.unit.dp
import app.chesstier.coach.reaction.Expression
import app.chesstier.journey.Roster
import app.chesstier.match.MatchPose
import app.chesstier.resources.Res
import app.chesstier.resources.sarah_bust
import app.chesstier.resources.sarah_bust_hd
import app.chesstier.resources.sarah_full_body
import app.chesstier.resources.sarah_neutral
import app.chesstier.resources.sarah_thinking
import app.chesstier.resources.coach_raffi
import app.chesstier.resources.coach_sara
import app.chesstier.resources.raffi_angry
import app.chesstier.resources.raffi_bust
import app.chesstier.resources.raffi_bust_hd
import app.chesstier.resources.raffi_celebrating
import app.chesstier.resources.raffi_challenging
import app.chesstier.resources.raffi_confident
import app.chesstier.resources.raffi_full_body
import app.chesstier.resources.raffi_neutral
import app.chesstier.resources.raffi_scared
import app.chesstier.resources.raffi_surprised
import app.chesstier.resources.raffi_thinking
import app.chesstier.resources.raffi_welcoming
import app.chesstier.resources.raffi_worried
import app.chesstier.ui.badge.InsigniaImages
import app.chesstier.ui.intro.interactionPortrait
import app.chesstier.ui.intro.introArt
import app.chesstier.ui.match.lessonBust
import app.chesstier.ui.match.matchPortrait
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * #583, AC-AUL-39 ("andar sem arte cai no retrato padrão, nunca na Sarah") e AC-AUL-23 (o tutor do andar aparece nas lições):
 * tutor sem arte usa o placeholder, com arte usa a arte, e a arte entra sozinha quando o arquivo existe (mesma convenção de nomes do Raffi, PR #862).
 */
@OptIn(ExperimentalTestApi::class)
class TutorArtTest {
    private val sarahBust = Res.drawable.sarah_bust
    private val sarahHd = Res.drawable.sarah_bust_hd
    private val sarahBody = Res.drawable.sarah_full_body
    private val sarahNeutral = Res.drawable.sarah_neutral
    private val sarahThinking = Res.drawable.sarah_thinking

    /** The fake build: Carol (floor 3) has only the files below; the floors 4-12 have none. */
    private val withCarolArt = TutorArtCatalog { name ->
        mapOf("carol_bust" to sarahBust, "carol_bust_hd" to sarahHd, "carol_full_body" to sarahBody, "carol_neutral" to sarahNeutral, "carol_thinking" to sarahThinking)[name]
    }
    private val noArt = TutorArtCatalog { null }

    @Test fun ac_aul_39_tutorWithoutArtHasNoPortraitSoTheScreenShowsThePlaceholder() {
        for (o in Roster.all.filter { it.floor in 3..12 }) {
            assertNull(TutorArt.face(o.name, MatchPose.Idle), "${o.id} has art? then the file belongs in the test fixture")
            assertNull(TutorArt.bust(o.name))
            assertNull(TutorArt.fullBody(o.id))
            assertNull(TutorArt.bustHd(o.id))
            assertNull(InsigniaImages.small(o.id))
            assertNull(matchPortrait(o.name, MatchPose.Idle, Expression.ANGRY))
            assertNull(lessonBust(o.name))
            assertNull(introArt(o.id))
            assertNull(interactionPortrait(o.id))
        }
    }

    @Test fun ac_aul_39_tutorWithArtUsesTheArtWithoutCodeChange() {
        assertEquals(sarahBust, withCarolArt.bust("Carol"))
        assertEquals(sarahHd, withCarolArt.bustHd("carol"))
        assertEquals(sarahBody, withCarolArt.fullBody("carol"))
        assertEquals(sarahNeutral, withCarolArt.face("Carol", MatchPose.Idle))
        assertEquals(sarahThinking, withCarolArt.face("Carol", MatchPose.Thinking))
        assertNull(noArt.bust("Carol"))
    }

    @Test fun ac_aul_39_faceWithoutTheAskedExpressionFallsBackToNeutralAndOtherTutorsStayWithoutArt() {
        assertEquals(sarahNeutral, withCarolArt.face("Carol", MatchPose.Idle, Expression.ANGRY))
        assertNull(withCarolArt.face("Roberto", MatchPose.Idle))
        assertNull(withCarolArt.bust("Roberto"))
    }

    @Test fun ac_aul_23_realArtOfSarahAndRaffiIsFoundByTheConvention() {
        assertNotNull(TutorArt.bust("Sarah")); assertNotNull(TutorArt.bust("Raffi"))
        assertNotNull(TutorArt.fullBody("raffi")); assertNotNull(TutorArt.bustHd("raffi"))
        assertEquals(Res.drawable.coach_raffi, TutorArt.coach("raffi"))
        assertEquals(Res.drawable.coach_sara, TutorArt.coach("sarah"))
        assertEquals(Res.drawable.raffi_thinking, TutorArt.face("Raffi", MatchPose.Thinking))
        assertNotNull(InsigniaImages.small("raffi"))
    }

    /** The placeholder fills the box of the portrait it replaces and shows the initial, in every tutor of floors 3-12, day and night. */
    @Test fun ac_aul_39_placeholderFillsItsBoxAndShowsTheTutorEveryFloor() {
        for (o in Roster.all.filter { it.floor in 3..12 }) for (night in listOf(false, true)) runScreenTest {
            setContent { ChessTierTheme(night = night) { TutorPlaceholder(o.name, Modifier.size(95.dp, 128.dp)) } }
            onNodeWithTag("tutor-placeholder-${o.id}").assertWidthIsEqualTo(95.dp).assertHeightIsEqualTo(128.dp)
        }
    }

    @Test fun ac_aul_39_placeholderCaptionShowsThePose() = runScreenTest {
        setContent { ChessTierTheme { TutorPlaceholder("Carol", Modifier.size(95.dp, 128.dp), caption = "pensando…") } }
        onNodeWithText("pensando…").assertExists()
    }

    /** AC-AUL-53: each of Raffi's ten expressions, his bust, bust HD and full body resolve to their own file (no expression falls back to another). */
    @Test fun ac_aul_53_everyRaffiExpressionResolvesToItsOwnFile() {
        val own = mapOf(
            Expression.NEUTRAL to Res.drawable.raffi_neutral, Expression.WELCOMING to Res.drawable.raffi_welcoming, Expression.WORRIED to Res.drawable.raffi_worried,
            Expression.SCARED to Res.drawable.raffi_scared, Expression.SURPRISED to Res.drawable.raffi_surprised, Expression.CELEBRATING to Res.drawable.raffi_celebrating,
            Expression.CONFIDENT to Res.drawable.raffi_confident, Expression.CHALLENGING to Res.drawable.raffi_challenging, Expression.ANGRY to Res.drawable.raffi_angry,
            Expression.THINKING to Res.drawable.raffi_thinking,
        )
        assertEquals(Expression.entries.toSet(), own.keys, "a new expression needs Raffi's art and a line here")
        for ((e, file) in own) assertEquals(file, TutorArt.face("Raffi", MatchPose.Idle, e), "Raffi ${e.id}")
        assertEquals(Res.drawable.raffi_bust, TutorArt.bust("Raffi"))
        assertEquals(Res.drawable.raffi_bust_hd, TutorArt.bustHd("raffi"))
        assertEquals(Res.drawable.raffi_full_body, TutorArt.fullBody("raffi"))
        assertEquals(own.values.toSet().size, own.size, "two expressions share a file")
    }
}

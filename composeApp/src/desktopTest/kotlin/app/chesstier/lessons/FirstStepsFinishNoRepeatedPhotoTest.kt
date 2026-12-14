package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-AUL-42 (#933, Tássio 14/12/2026: "Essa parte a foto ficou repetida, não precisa disso."): na tela
 * "Primeiros passos completos!" a Sarah aparece só pelo retrato ao lado do balão; nada de imagem grande
 * de destaque entre o título e o balão.
 */
@OptIn(ExperimentalTestApi::class)
class FirstStepsFinishNoRepeatedPhotoTest {
    @Test fun ac_aul_42_finishScreenShowsSarahOnlyOnce() = runComposeUiTest {
        setContent {
            ChessTierTheme(night = true) {
                PaperBackground { FirstStepsContent(FirstStepsFlow(stage = FirstStepsStage.FINISH), {}, {}, {}) }
            }
        }
        onAllNodesWithTag("sarah-bust").assertCountEquals(1)
        val titleBottom = onNodeWithText("Primeiros passos completos!").getUnclippedBoundsInRoot().bottom
        val coachTop = onNodeWithTag("sarah-area").getUnclippedBoundsInRoot().top
        // Com a imagem grande (180 dp) o balão ficava mais de 180 dp abaixo do título; sem ela, só o respiro do layout.
        assertTrue(coachTop - titleBottom < 100.dp, "Sarah's coach row starts ${coachTop - titleBottom} below the title: a big photo sits between them")
    }
}

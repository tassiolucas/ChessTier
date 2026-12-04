package app.chesstier.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.review.ChanceGain
import app.chesstier.review.MissedChanceNote
import app.chesstier.review.ReviewDetail
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #660 (QA): o card da revisão mostrava "41%% → 58%%"; no Compose Multiplatform o `%%` não é escape, vai literal para a tela. */
@OptIn(ExperimentalTestApi::class)
class ReviewDetailCardTest {
    private val detail = ReviewDetail(emptyList(), listOf("g4", "Dh4"), listOf("dxe6"), winBefore = 41.2, winAfter = 58.4)

    @Test
    fun cardShowsOnePercentSignAndNeverTwo() = runComposeUiTest {
        setContent { ChessTierTheme(night = false) { ReviewDetailCard(detail) } }
        onNodeWithText("Chance de vitória: 41% → 58%").assertExists()
        val texts = onAllNodesWithAnyText().flatMap { it }
        assertTrue(texts.none { "%%" in it }, "'%%' na tela: $texts")
    }

    @Test
    fun missedChanceLineNamesTheLoosePieceAndTheWinningMove() = runComposeUiTest {
        // AC-REV-11 (#772): "aqui o bispo dele ficou solto; dava para ganhar com ..." no lance seguinte do jogador.
        val chance = detail.copy(missedChance = MissedChanceNote("o bispo", "Bxd5"))
        setContent { ChessTierTheme(night = false) { ReviewDetailCard(chance) } }
        onNodeWithText("Chance perdida: aqui o bispo dele ficou solto; dava para ganhar com Bxd5.").assertExists()
    }

    @Test
    fun missedChanceLineSaysMateAndMaterialInsteadOfTheGenericText() = runComposeUiTest {
        // AC-REV-12 (#831): o texto diz o que o adversário deixou.
        val mate = detail.copy(missedChance = MissedChanceNote(null, "Dh5#", ChanceGain.MATE))
        setContent { ChessTierTheme(night = false) { ReviewDetailCard(mate) } }
        onNodeWithText("Chance perdida: o lance dele deixou o rei sem saída; dava para dar mate com Dh5#.").assertExists()
    }

    @Test
    fun missedChanceLineSaysFreeMaterial() = runComposeUiTest {
        val material = detail.copy(missedChance = MissedChanceNote(null, "Cxe4", ChanceGain.MATERIAL))
        setContent { ChessTierTheme(night = false) { ReviewDetailCard(material) } }
        onNodeWithText("Chance perdida: o lance dele deixou material de graça; dava para ganhar com Cxe4.").assertExists()
    }

    @Test
    fun seizedChanceLineNamesWhatTheOpponentLeftAndTheMovePlayed() = runComposeUiTest {
        val seized = detail.copy(seizedChance = MissedChanceNote("o bispo", "Cxg4", ChanceGain.MATERIAL))
        setContent { ChessTierTheme(night = false) { ReviewDetailCard(seized) } }
        onNodeWithText("Chance aproveitada: aqui o bispo dele ficou solto, e você ganhou com Cxg4.").assertExists()
    }

    @Test
    fun noMissedChanceLineWhenThePlayerTookTheChance() = runComposeUiTest {
        setContent { ChessTierTheme(night = false) { ReviewDetailCard(detail) } }
        assertTrue(onAllNodesWithAnyText().flatMap { it }.none { "Chance perdida" in it })
    }

    @Test
    fun noStringResourceCarriesADoublePercent() {
        val dir = File("src/commonMain/composeResources").takeIf { it.isDirectory } ?: File("composeApp/src/commonMain/composeResources")
        val offenders = dir.walkTopDown().filter { it.name.endsWith(".xml") }
            .flatMap { f -> f.readLines().withIndex().filter { "%%" in it.value }.map { "${f.name}:${it.index + 1}" } }.toList()
        assertEquals(emptyList<String>(), offenders)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithAnyText(): List<List<String>> =
        onAllNodes(SemanticsMatcher("text") { it.config.getOrNull(SemanticsProperties.Text) != null }).fetchSemanticsNodes()
            .map { n -> n.config[SemanticsProperties.Text].map { it.text } }
}

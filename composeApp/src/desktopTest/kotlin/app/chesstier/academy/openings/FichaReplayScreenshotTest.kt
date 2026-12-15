package app.chesstier.academy.openings

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.chesstier.runScreenTest
import androidx.compose.ui.graphics.asSkiaBitmap
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertNotNull
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** Ficha opens on the initial position and plays by itself; shots at start, middle and end, day and night. */
@OptIn(ExperimentalTestApi::class)
class FichaReplayScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val book = assertNotNull(FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText()))
    private val ficha = book.fichas.first { it.id == "larsen" }
    private val replay = assertNotNull(PlayFromHere.replay(ficha))

    private fun androidx.compose.ui.test.ComposeUiTest.shoot(name: String) {
        waitForIdle()
        val bmp = onRoot().captureToImage().asSkiaBitmap()
        File(out, "$name.png").writeBytes(assertNotNull(Image.makeFromBitmap(bmp).encodeToData(EncodedImageFormat.PNG)).bytes)
    }

    /**
     * Com `mainClock.autoAdvance = false` (Compose 1.9) o clique só muda o estado; a recomposição que troca Pausar por Continuar
     * acontece no próximo frame, que `waitForIdle` sozinho não gera. Por isso todo clique daqui avança um frame (era o "Continuar não encontrado" do regressivo 49481181370).
     */
    private fun androidx.compose.ui.test.ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performClick(); mainClock.advanceTimeByFrame(); waitForIdle()
    }

    /** Each move needs a recomposition to schedule the next one, so the clock moves one move at a time. */
    private fun androidx.compose.ui.test.ComposeUiTest.playMoves(n: Int) = repeat(n) {
        mainClock.advanceTimeBy(FichaReplay.STEP_MS + 50); waitForIdle()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.content(night: Boolean, reduce: Boolean = false) = setContent {
        CompositionLocalProvider(LocalReduceMotion provides reduce) {
            ChessTierTheme(night = night) { PaperBackground { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(392.dp, 1100.dp)) { FichaContent(ficha, replay, onTrain = {}, onPlayHere = {}, autoplay = true) } } }
        }
    }

    @Test fun playsFromTheStartToTheEndDayAndNight() {
        for (night in listOf(false, true)) runScreenTest {
            mainClock.autoAdvance = false
            content(night)
            val tag = if (night) "night" else "day"
            shoot("replay-start-$tag")
            playMoves(2)
            shoot("replay-middle-$tag")
            playMoves(replay.sans.size)
            shoot("replay-end-$tag")
            onNodeWithText("Ver de novo").assertExists()
            onNodeWithText("Continuar").assertDoesNotExist()
            onNodeWithText("Pausar").assertDoesNotExist()
            onNodeWithText("Rever do início").assertDoesNotExist()
        }
    }

    @Test fun pauseStopsAndRestartPlaysAgain() = runScreenTest {
        mainClock.autoAdvance = false
        content(night = false)
        playMoves(1)
        tap("Pausar")
        onNodeWithText("Continuar").assertExists()
        playMoves(3)
        onNodeWithText("Continuar").assertExists()
        tap("Rever do início")
        onNodeWithText("Pausar").assertExists()
    }

    @Test fun labelsFollowTheStateAndTheEndHasOneButton() = runScreenTest {
        mainClock.autoAdvance = false
        content(night = false)
        playMoves(1)
        onNodeWithText("Pausar").assertExists(); onNodeWithText("Rever do início").assertExists()
        tap("Pausar")
        onNodeWithText("Continuar").assertExists(); onNodeWithText("Pausar").assertDoesNotExist()
        tap("Continuar")
        playMoves(replay.sans.size)
        onNodeWithText("Ver de novo").assertExists()
        tap("Ver de novo")
        onNodeWithText("Pausar").assertExists()
    }

    @Test fun reducedMotionOffersNoPlayback() = runScreenTest {
        mainClock.autoAdvance = false
        content(night = false, reduce = true)
        playMoves(3)
        onNodeWithText("Pausar").assertDoesNotExist()
        onNodeWithText("Continuar").assertDoesNotExist()
        onNodeWithText("Rever do início").assertExists()
    }
}

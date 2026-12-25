package app.chesstier.academy.training

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.academy.AcademyCatalog
import app.chesstier.academy.AcademyStore
import app.chesstier.academy.AcademyWelcome
import app.chesstier.academy.registeredAcademyAreas
import app.chesstier.training.learn.Medal
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.TrainingAnswer
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.DayColors
import app.chesstier.ui.HelpContent
import app.chesstier.ui.NightColors
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat

/**
 * AC-LAY-18 (#997): as telas novas da Academia seguem o design system do Penpot, sem estilo próprio.
 * Aqui: nada de laranja em botão, título ou texto corrido nas telas do escopo (varredura de pixels e do código),
 * e os prints de cada estado (retrato, paisagem 640x360, fonte 1,3 e noite) em build/screenshots/pr997.
 */
class AcademyDsPr997ScreenshotTest {
    private val out = File("build/screenshots/pr997").apply { mkdirs() }
    private val pack: TrainingPack = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/italiana.json").readText())!!
    private val noActions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})
    private companion object { const val SETTLE_ARROWS = true }
    private val rows = listOf(ChapterRow(1, 0, 4, 3), ChapterRow(2, 4, 4, 2), ChapterRow(3, 8, 3, 0))

    private fun TrainingFlow.rest() { while (settling != null) settled() }
    private fun subject() = TrainingSubject(pack.id, null, null, null)

    /**
     * [settle]: avança o relógio do teste além dos 450 ms da seta do ChessBoard (que cresce da origem ao destino, #924) antes de
     * capturar; sem isso o print pega o primeiro quadro, com "Siga a seta" e nenhuma seta.
     */
    private fun render(w: Int, h: Int, font: Float, night: Boolean, settle: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit): Bitmap {
        val scene = ImageComposeScene(w * 2, h * 2, Density(2f, font)) { ChessTierTheme(night = night) { AppBoard(night) { PaperBackground { content() } } } }
        scene.render(0); scene.render(250_000_000L)
        if (settle) for (ms in 500L..2_000L step 250L) scene.render(ms * 1_000_000L)
        val image = scene.render(if (settle) 2_500_000_000L else 1_000_000_000L)
        val bmp = Bitmap.makeFromImage(image)
        image.close(); scene.close()
        return bmp
    }

    private fun hasColor(bmp: Bitmap, target: Color): Boolean {
        val t = target.toArgb()
        for (y in 0 until bmp.height) for (x in 0 until bmp.width) {
            val p = bmp.getColor(x, y)
            if (abs(((p shr 16) and 0xFF) - ((t shr 16) and 0xFF)) < 6 && abs(((p shr 8) and 0xFF) - ((t shr 8) and 0xFF)) < 6 && abs((p and 0xFF) - (t and 0xFF)) < 6) return true
        }
        return false
    }

    private fun noOrange(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        for (night in listOf(false, true)) {
            val bmp = render(360, 1000, 1f, night, content = content)
            assertTrue(hasColor(bmp, if (night) NightColors.ink else DayColors.ink), "detector sanity: ink found in $name")
            assertTrue(!hasColor(bmp, if (night) NightColors.accent else DayColors.accent), "orange in $name (night=$night)")
        }
    }

    private fun learnedFlow(): TrainingFlow {
        val flow = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
        flow.start(); flow.rest()
        assertIs<TrainingAnswer.Right>(flow.play("e2", "e4")); flow.rest()
        return flow
    }

    @Test fun `AC-LAY-18 the chapters card has no orange (stars, current chapter and medal are ink, support and squares)`() =
        noOrange("chapters card") { Box(Modifier.padding(16.dp)) { ChaptersCard(rows, 2, Medal.BRONZE, {}) } }

    @Test fun `AC-LAY-18 the learned card with ver mais and the plan question has no orange`() {
        val learned = checkNotNull(assertIs<TrainingView.Run>(learnedFlow().view()).learned)
        noOrange("learned card") { Box(Modifier.padding(16.dp)) { LearnedCard(learned, true, {}) } }
    }

    @Test fun `AC-LAY-18 the welcome sheet has no orange (Mais na Ajuda is a text button)`() {
        val kv = InMemoryKeyValueStore()
        val state = AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
        val ui = AcademyWelcome(kv).onEntry()
        noOrange("welcome sheet") { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}, welcome = ui) }
    }

    @Test fun `AC-LAY-18 the screens of the scope never read the accent colour`() {
        val root = File("src/commonMain/kotlin/app/chesstier")
        listOf("academy/training/TrainingLearn.kt", "ui/academy/AcademyWelcomeSheet.kt", "ui/kit/LinkRow.kt").forEach {
            assertTrue(!Regex("""\.accent\b""").containsMatchIn(File(root, it).readText()), "$it reads the accent colour")
        }
    }

    private fun save(name: String, label: String, bmp: Bitmap) {
        val data = org.jetbrains.skia.Image.makeFromBitmap(bmp).encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")
        File(out, "$name-$label.png").writeBytes(data.bytes)
    }

    private val variants = listOf(
        Triple("retrato", Triple(360, 1250, 1f), false), Triple("paisagem", Triple(640, 360, 1f), false),
        Triple("fonte13", Triple(360, 1600, 1.3f), false), Triple("noite", Triple(360, 1250, 1f), true),
    )

    private fun shootAll(name: String, settled: Boolean = false, arrows: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
        variants.forEach { (label, size, night) ->
            // Reduzir movimento = a imagem final da celebração (sem entrada animada), como no CelebrationScreenshotTest.
            val framed: @androidx.compose.runtime.Composable () -> Unit = { androidx.compose.runtime.CompositionLocalProvider(app.chesstier.ui.LocalReduceMotion provides settled) { content() } }
            save(name, label, render(size.first, size.second, size.third, night, arrows, framed))
        }
    }

    /** Pixels que mudam quando as setas do [view] são tiradas: prova que a seta está no quadro capturado. */
    private fun arrowPixels(view: TrainingView.Run, ctx: TrainingContext): Int {
        val withArrow = render(360, 1250, 1f, false, SETTLE_ARROWS) { TrainingScreen(view, ctx, null, noActions) }
        val without = render(360, 1250, 1f, false, SETTLE_ARROWS) { TrainingScreen(view.copy(arrows = emptyList()), ctx, null, noActions) }
        var n = 0
        for (y in 0 until withArrow.height) for (x in 0 until withArrow.width) if (withArrow.getColor(x, y) != without.getColor(x, y)) n++
        return n
    }

    /** AC-TAB-12: the print wears the player's Clássico (default preference), through the app's own ProvidePlayerBoard; never the hatched Jornal fallback. */
    @Test fun `AC-TAB-12 the guided print wears the players Classico and no other board`() {
        val flow = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
        flow.start(); flow.rest()
        val ctx = trainingContext(subject(), flow, null, null)
        for (night in listOf(false, true)) {
            var ambient: app.chesstier.ui.ChessStyle? = null
            val bmp = render(360, 1250, 1f, night, SETTLE_ARROWS) {
                ambient = app.chesstier.ui.LocalChessStyle.current
                TrainingScreen(flow.view(), ctx, null, noActions)
            }
            val classico = app.chesstier.journey.OpponentBoards.GENERIC.skin.colors(night)
            val board = checkNotNull(ambient).board
            assertTrue(board.pattern != app.chesstier.ui.SquarePattern.Halftone, "hatched Jornal board (night=$night)")
            assertTrue(board.light.toArgb() == Color(classico.light.toInt()).toArgb() && board.dark.toArgb() == Color(classico.dark.toInt()).toArgb(), "not the player's Clássico (night=$night)")
            assertTrue(hasColor(bmp, Color(classico.dark.toInt())), "Clássico dark square missing from the print (night=$night)")
        }
    }

    @Test fun `AC-LAY-18 AC-ANI-08 the guided print shows the arrow, not the first frame of its growth`() {
        val flow = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
        flow.start(); flow.rest()
        val view = assertIs<TrainingView.Run>(flow.view())
        assertTrue(view.arrows.isNotEmpty(), "the guided state has an arrow to show")
        val ctx = trainingContext(subject(), flow, null, null).copy(chapters = rows, chapter = 2, medal = Medal.BRONZE, chapterStars = 2)
        assertTrue(arrowPixels(view, ctx) > 500, "the arrow is drawn in the captured guided frame")
    }

    @Test fun `AC-LAY-18 prints of every state`() {
        val chapterCtx = { flow: TrainingFlow -> trainingContext(subject(), flow, null, null).copy(chapters = rows, chapter = 2, medal = Medal.BRONZE, chapterStars = 2) }
        val flow = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
        shootAll("treino-intro") { TrainingScreen(flow.view(), chapterCtx(flow), null, noActions) }
        flow.start(); flow.rest()
        shootAll("treino-guiado", arrows = SETTLE_ARROWS) { TrainingScreen(flow.view(), chapterCtx(flow), null, noActions) }
        assertIs<TrainingAnswer.Right>(flow.play("e2", "e4")); flow.rest()
        shootAll("treino-pergunta") { TrainingScreen(flow.view(), chapterCtx(flow), null, noActions) }
        val q = checkNotNull(assertIs<TrainingView.Run>(flow.view()).learned?.quiz)
        flow.answerQuiz(q.correct)
        shootAll("treino-acertou", arrows = SETTLE_ARROWS) { TrainingScreen(flow.view(), chapterCtx(flow), null, noActions) }
        val wrong = learnedFlow()
        val wq = checkNotNull(assertIs<TrainingView.Run>(wrong.view()).learned?.quiz)
        wrong.answerQuiz((wq.correct + 1) % wq.options.size)
        shootAll("treino-errou", arrows = SETTLE_ARROWS) { TrainingScreen(wrong.view(), chapterCtx(wrong), null, noActions) }
        val done = TrainingView.Done(10, 0, 0, 0)
        shootAll("treino-fim", settled = true) { TrainingScreen(done, chapterCtx(flow).copy(eloBefore = 612, eloAfter = 624, reviewDays = 1), null, noActions) }
        val kv = InMemoryKeyValueStore()
        val state = AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
        val ui = AcademyWelcome(kv).onEntry()
        shootAll("boas-vindas") { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}, welcome = ui) }
        assertTrue(File(out, "treino-fim-retrato.png").length() > 0)
    }
}

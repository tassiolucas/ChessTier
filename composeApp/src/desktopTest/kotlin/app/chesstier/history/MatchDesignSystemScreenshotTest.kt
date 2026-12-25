package app.chesstier.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.AppPlayerBoard
import app.chesstier.data.GameRecord
import app.chesstier.ui.ChessStyles
import app.chesstier.ui.LocalChessStyle
import app.chesstier.data.PlayerProfile
import app.chesstier.home.HomeUiState
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.LessonProgress
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import app.chesstier.engagement.UtcOffset
import app.chesstier.platform.epochMillisOfIso
import app.chesstier.platform.isoTimestamp
import app.chesstier.review.ReviewAvailability
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.history.MatchHistoryContent
import app.chesstier.ui.history.MatchReplayContent
import app.chesstier.ui.history.ReplayReviewState
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * AC-LAY-18: the games list and the game move by move follow the Penpot design system (5d, 5b, 6e, 6h, 6d), with nothing new in style.
 * Set `DS_PRINTS_DIR` to also write a PNG of every state and viewport (the prints put beside the Penpot references).
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class MatchDesignSystemScreenshotTest {
    private val dayMs = 86_400_000L
    private val today = checkNotNull(epochMillisOfIso("2026-12-24T00:00:00Z")) / dayMs
    private val scholar = "1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 4. Qxf7#"
    private val ruy = "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 d6"

    private fun game(id: String, daysAgo: Int, result: String, color: String = "white", opponentId: String? = null, mode: String = "free", lesson: Int? = null, pgn: String = scholar) =
        GameRecord(
            id = id, playedAt = isoTimestamp((today - daysAgo) * dayMs + 15 * 3_600_000L), result = result, pgn = pgn, userColor = color,
            engineElo = 700, opponentId = opponentId, free = mode == "free", mode = mode, lessonNumber = lesson,
        )

    private val games = listOf(
        game("g1", 0, "1-0", opponentId = "raffi", mode = "lesson", lesson = 13),
        game("g2", 0, "1/2-1/2", color = "black", pgn = ruy),
        game("g3", 1, "1-0", opponentId = "sarah", mode = "challenge"),
        game("g4", 1, "0-1", opponentId = "sarah", mode = "lesson", lesson = 15, pgn = ruy),
        game("g5", 9, "0-1", pgn = "1. f3 e5 2. g4 Qh4#"),
    )
    private fun history(records: List<GameRecord> = games) = MatchHistory.of(records, MatchFilter.ALL, today, UtcOffset { 0L })
    private val review = ReplayReviewState(ReviewAvailability.MOMENTS, moments = 2, withTutor = true)

    private enum class Vp(val slug: String, val w: Int, val h: Int, val font: Float, val night: Boolean = false) {
        PORTRAIT("retrato", 360, 800, 1f), LANDSCAPE("paisagem", 640, 360, 1f),
        BIG_FONT("fonte13", 360, 800, 1.3f), LANDSCAPE_BIG_FONT("paisagem-fonte13", 640, 360, 1.3f), NIGHT("noite", 360, 800, 1f, night = true),
    }

    private var seenStyle: String? = null

    private fun shoot(name: String, vp: Vp, content: @Composable () -> Unit, check: SkikoComposeUiTest.() -> Unit = {}) {
        runSkikoComposeUiTest(size = Size(vp.w.toFloat(), vp.h.toFloat()), density = Density(1f, vp.font)) {
            mainClock.autoAdvance = false
            // The same path as the app: ProvidePlayerBoard with the default preference (Clássico), never the Jornal fallback of LocalChessStyle.
            setContent { ChessTierTheme(night = vp.night) { PaperBackground { AppPlayerBoard { seenStyle = LocalChessStyle.current.id; content() } } } }
            repeat(8) { mainClock.advanceTimeBy(250); Thread.sleep(40) }
            check()
            System.getenv("DS_PRINTS_DIR")?.let { dir ->
                val bytes = checkNotNull(Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)).bytes
                File(dir).also { it.mkdirs() }.resolve("$name-${vp.slug}.png").writeBytes(bytes)
            }
        }
    }

    private val allViewports = Vp.entries
    private fun every(name: String, content: @Composable () -> Unit, only: Set<Vp> = allViewports.toSet(), check: SkikoComposeUiTest.(Vp) -> Unit) {
        for (vp in allViewports) if (vp in only) shoot(name, vp, content) { check(vp) }
    }

    @Test fun acLay18TheScreensWearThePlayersBoardAsTheAppDoesNotTheJornalFallback() {
        val record = games.first()
        val replay = checkNotNull(MatchHistory.entryOf(record)) to MatchReplay.of(record)
        every("partida-lance-a-lance-final", { MatchReplayContent(replay.first, replay.second, review, {}, {}) }, only = setOf(Vp.PORTRAIT, Vp.NIGHT)) { vp ->
            // The player's default board is Clássico (CommonBoardSet.CLASSICO = the generic wooden skin), as `App` provides it.
            assertTrue(seenStyle!!.startsWith("opponent_generic_"), "${vp.slug}: board $seenStyle")
            assertNotEquals(ChessStyles.Jornal.id, seenStyle)
        }
    }

    @Test fun acLay18TheListIsCalledReviewGamesWithTheAcademyHeaderAndNoColouredResult() {
        every("revisar-partidas-com-partidas", { MatchHistoryContent(history(), {}, {}, {}) }) { vp ->
            onNodeWithText("SUAS PARTIDAS").assertExists() // the plate, centered beside the back arrow (6e)
            onNodeWithText("Revisar partidas").assertExists()
            assertEquals(0, onAllNodesWithText("Histórico").fetchSemanticsNodes().size)
            // The plate is on the arrow's line, above the title.
            val plate = onNodeWithText("SUAS PARTIDAS").fetchSemanticsNode().boundsInRoot
            val title = onNodeWithText("Revisar partidas").fetchSemanticsNode().boundsInRoot
            assertTrue(plate.bottom <= title.top, "${vp.slug}: plate above the title")
            assertTrue(plate.top < 48f, "${vp.slug}: plate on the header line")
            // No result square with a letter, no coloured bar.
            listOf("V", "E", "D").forEach { assertEquals(0, onAllNodesWithText(it).fetchSemanticsNodes().size, "${vp.slug}: square $it") }
            // The row speaks the result: "Vitória · 4 lances · de brancas".
            assertTrue(onAllNodesWithText("Vitória · 4 lances · de brancas").fetchSemanticsNodes().isNotEmpty(), "${vp.slug}: row line")
        }
    }

    @Test fun acLay18TheNumbersAreTheCellStripAndTheFilterIsOneSegmentedRow() {
        every("revisar-partidas-com-partidas", { MatchHistoryContent(history(), {}, {}, {}) }) { vp ->
            listOf("VITÓRIAS", "EMPATE", "DERROTAS").forEach { assertEquals(1, onAllNodesWithText(it).fetchSemanticsNodes().size, "${vp.slug}: cell $it") }
            // No label breaks in the middle of a word: each one is a single line as tall as the others.
            val labels = listOf("VITÓRIAS", "EMPATE", "DERROTAS").map { onNodeWithText(it).fetchSemanticsNode().boundsInRoot }
            assertEquals(1, labels.map { it.height }.distinct().size, "${vp.slug}: cell labels on one line")
            val tabs = listOf("all", "wins", "draws", "losses").map { onNodeWithTag("history-filter-$it").fetchSemanticsNode().boundsInRoot }
            assertEquals(1, tabs.map { it.top }.distinct().size, "${vp.slug}: the four filters are on one line")
            assertEquals(1, tabs.map { it.height }.distinct().size, "${vp.slug}: no filter wraps")
            assertTrue(tabs.all { it.height < 60f }, "${vp.slug}: one line per filter")
            tabs.zipWithNext().forEach { (a, b) -> assertTrue(a.right <= b.left + 1f, "${vp.slug}: filters side by side") }
            listOf("Todas", "Vitórias", "Empates", "Derrotas").forEach { onNodeWithText(it).assertExists() }
        }
    }

    @Test fun acLay18TheEmptyListIsAShortSpeechAndOnePrimaryButton() {
        every("revisar-partidas-vazio", { MatchHistoryContent(history(emptyList()), {}, {}, {}) }) { vp ->
            onNodeWithText("Jogue uma partida até o fim e ela fica guardada aqui.").assertExists()
            onNodeWithTag("history-empty-play").assertExists()
            assertEquals(0, onAllNodesWithTag("history-stats").fetchSemanticsNodes().size, vp.slug)
            onNodeWithText("Revisar partidas").assertExists()
        }
    }

    @Test fun acLay18TheGameMoveByMoveHasTheSameHeaderTheResultLineAndOnePrimaryButton() {
        val record = games.first()
        every("partida-lance-a-lance-final", { MatchReplayContent(checkNotNull(MatchHistory.entryOf(record)), MatchReplay.of(record), review, {}, {}) }) { vp ->
            onNodeWithText("PARTIDA").assertExists()
            onNodeWithText("Lição 13 · Raffi").assertExists()
            onNodeWithText("Vitória · 4 lances · de brancas").assertExists()
            assertNotNull(onNodeWithTag("replay-board").fetchSemanticsNode(), vp.slug)
            listOf("V", "E", "D").forEach { assertEquals(0, onAllNodesWithText(it).fetchSemanticsNodes().size, "${vp.slug}: square $it") }
            onNodeWithTag("replay-review").assertExists()
        }
    }

    @Test fun acLay18EveryOtherStateOfTheScreensIsDrawnWithTheSameParts() {
        val filtered = MatchHistory.of(games.filter { it.result != "1/2-1/2" }, MatchFilter.DRAWS, today, UtcOffset { 0L }) // no draw among the games
        every("revisar-partidas-filtro-sem-resultado", { MatchHistoryContent(filtered, {}, {}, {}) }) { vp ->
            onNodeWithText("Nenhuma partida com esse resultado.").assertExists()
            onNodeWithTag("history-filtered-out").assertExists()
            assertTrue(vp.w > 0)
        }
        val record = games.first()
        val entry = checkNotNull(MatchHistory.entryOf(record))
        every("partida-lance-a-lance-limpa", { MatchReplayContent(entry, MatchReplay.of(record), ReplayReviewState(ReviewAvailability.CLEAN, 0, withTutor = true), {}, {}) }, only = setOf(Vp.PORTRAIT)) {
            onNodeWithTag("replay-clean").assertExists()
        }
        every("partida-lance-a-lance-sem-analise", { MatchReplayContent(entry, MatchReplay.of(record), ReplayReviewState(ReviewAvailability.UNAVAILABLE, 0, withTutor = true), {}, {}) }, only = setOf(Vp.PORTRAIT)) {
            onNodeWithTag("replay-analysis-retry").assertExists()
        }
        val broken = game("broken", 0, "1-0", pgn = "1. e4 e5 2. Ke3")
        every("partida-lance-a-lance-sem-lances", { MatchReplayContent(checkNotNull(MatchHistory.entryOf(broken)), MatchReplay.of(broken), ReplayReviewState(ReviewAvailability.UNAVAILABLE, 0, withTutor = false), {}, {}) }, only = setOf(Vp.PORTRAIT)) {
            onNodeWithTag("replay-unavailable").assertExists()
        }
        val home = HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = 312), JourneyProgress(), record, LessonProgress(completed = 4, firstSteps = true))
        every("inicio-com-partidas", { HomeHubContent(home, HomeHubActions({}, {}, {}, {}), history = history().stats) }) {
            onNodeWithText("Revisar partidas").assertExists()
            onNodeWithText("Última: vitória contra Raffi · 4 lances").assertExists()
        }
    }

    @Test fun acLay18TheScreensUseOnlyWhatTheDesignSystemAlreadyHas() {
        val dir = File("src/commonMain/kotlin/app/chesstier/ui/history")
        val source = listOf("MatchHistoryScreen.kt", "MatchReplayScreen.kt").joinToString("\n") { File(dir, it).readText() }
        listOf("Color(0x", "RoundedCornerShape", "CircleShape", "flatShadow", "colors.good", "colors.bad", "colors.accent", "OutcomeSquare", "TextStyle(", "FontFamily", "emoji").forEach {
            assertFalse(source.contains(it), "the history screens must not use $it")
        }
        assertFalse(Regex("fontSize = (?!(32|14|15|16)\\.sp)\\d+\\.sp").containsMatchIn(source), "no text size outside the ones of the design system")
    }
}

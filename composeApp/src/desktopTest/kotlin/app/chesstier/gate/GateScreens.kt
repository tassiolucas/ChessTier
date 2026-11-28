package app.chesstier.gate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade
import app.chesstier.badge.collectibles
import app.chesstier.game.PlayerColor
import app.chesstier.intro.IntroTimeline
import app.chesstier.journey.Conquest
import app.chesstier.journey.EloChange
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.lessons.TutorLessons
import app.chesstier.mistakes.MistakeOrigin
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.navigation.LaunchTarget
import app.chesstier.ui.badge.CollectibleDetail
import app.chesstier.ui.intro.IntroFrame
import app.chesstier.ui.lessons.LessonCompleteScreen

/** One print of the gate: a screen of the QA map in one state. */
internal class GateScreen(
    val id: String,
    val state: String,
    val stack: BackStack? = null,
    val board: Boolean = false,
    /** Sarah's lessons already done. */
    val lessonsDone: Int = 0,
    /** The journey is saved with Sarah beaten (Raffi's floor open, the first insignia earned). */
    val journey: JourneyProgress? = null,
    val taps: List<String> = emptyList(),
    /** Screens that need no navigation are composed directly, inside the theme and the paper. */
    val direct: (@Composable () -> Unit)? = null,
    val modal: Boolean = false,
    /** The opponent answers off the main thread (game in progress): the print waits until it and the coach's face are stable (#682). */
    val awaitsOpponent: Boolean = false,
    val setup: suspend (TrainingFacade) -> Unit = {},
)

internal val PROGRESS_JOURNEY = JourneyProgress(
    listOf(FloorProgress.Won, FloorProgress.Unlocked) + List(Roster.FLOORS - 2) { FloorProgress.Locked },
    mapOf("sarah" to Conquest("2026-11-16T10:00:00Z", 1180)),
)

private const val SCHOLAR_MATE_IN_ONE = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
private val LONG_BUBBLE = "Essa dama saiu cedo demais e o peão de f7 estava protegido pelo rei. Antes de capturar, pergunte: quem defende a casa? Quer voltar o lance e procurar outro plano, ou seguir jogando para ver a resposta?"

@Composable
private fun LongBubbleMatch() {
    val moves = listOf("e4", "e5", "Qh5", "Nc6", "Qxf7")
    app.chesstier.ui.match.MatchContent(
        app.chesstier.match.MatchUiState.of(2, "Sarah", PlayerColor.WHITE, true, "r1bqkbnr/pppp1Qpp/2n5/4p3/4P3/8/PPPP1PPP/RNB1KBNR b KQkq - 0 3", 582_000, 541_000, moves),
        listOf(LONG_BUBBLE),
        app.chesstier.match.HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {},
        inPlaceOfMoveBar = {
            Row(Modifier.fillMaxWidth().testTag("teaching-choice"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((label, primary) in listOf("Seguir jogando" to true, "Tentar de novo" to false, "Voltar meu lance" to false)) app.chesstier.ui.kit.DsButton(label, {}, Modifier.weight(1f), primary = primary)
            }
        },
    ) { app.chesstier.ui.ChessBoardView(app.chesstier.chess.ChessGame.STARTING_PLACEMENT, PlayerColor.WHITE, null, null, Modifier.board()) }
}

private const val START_PLACEMENT_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/** Three mistakes in two themes, for the Treino livre theme list (AC-TRE-16). */
private fun TrainingFacade.seedThemedMistakes() {
    reportMistake(MistakeOrigin.PUZZLE, SCHOLAR_MATE_IN_ONE, "h5f7", "", "Mate em 1")
    reportMistake(MistakeOrigin.PUZZLE, START_PLACEMENT_FEN, "e2e4", "", "Garfo")
    reportMistake(MistakeOrigin.PUZZLE, START_PLACEMENT_FEN, "d2d4", "", "Garfo")
}

/** The screens of `docs/qa/mapa-de-telas.json` and their relevant states. Every id of the map must be here (see [PrintGateMapTest]). */
internal object GateScreens {
    private fun link(target: String) = checkNotNull(LaunchTarget.resolve(target)) { "deeplink $target não resolve" }
    private fun full(d: Destination.FullScreen) = BackStack(screens = listOf(d))
    private val scholarOpening: suspend (TrainingFacade) -> Unit = { it.startGame(PlayerColor.WHITE); it.simulateUci("e2e4"); it.simulateUci("g1f3") }

    /** id -> prints (the first one is the default state). */
    val byId: Map<String, List<GateScreen>> = buildMap {
        fun add(vararg s: GateScreen) { put(s.first().id, s.toList()) }
        fun deep(id: String, target: String, board: Boolean = false, extra: List<GateScreen> = emptyList()) =
            add(GateScreen(id, "vazio", link(target), board), *extra.toTypedArray())

        add(GateScreen("welcome", "primeira-abertura", full(Destination.Welcome)))
        add(
            GateScreen("home", "vazio", link("home")),
            GateScreen("home", "com-progresso", link("home"), lessonsDone = 3, journey = PROGRESS_JOURNEY),
        )
        add(GateScreen("board-picker", "padrao", full(Destination.BoardPicker)))
        // Meu progresso (#60) entrou na main depois do mapa do gate; sem esta linha o PrintGateMapTest reprova.
        add(
            GateScreen("progress", "sem-progresso", link("progress")),
            GateScreen("progress", "com-progresso", link("progress"), lessonsDone = 3, journey = PROGRESS_JOURNEY),
        )

        deep("free-play", "free-play", extra = listOf(GateScreen("free-play", "com-partida", link("free-play"), setup = scholarOpening, awaitsOpponent = true)))
        deep("free-setup", "free-play/setup")
        add(
            GateScreen("free-match", "com-lances", full(Destination.Match()), board = true, setup = scholarOpening, awaitsOpponent = true),
            GateScreen("free-match", "balao-longo", full(Destination.Match()), board = true, direct = { LongBubbleMatch() }),
        )
        add(
            GateScreen("mistake-review", "vazio", link("free-play/review")),
            // AC-TRE-16 (#694): the list of themes comes first; "Revisar tudo" opens the position.
            GateScreen("mistake-review", "por-tema", link("free-play/review")) { it.seedThemedMistakes() },
            GateScreen("mistake-review", "com-posicao", link("free-play/review"), board = true, taps = listOf("Revisar tudo (3)")) { it.seedThemedMistakes() },
        )

        add(
            GateScreen("lessons-map", "vazio", link("lessons")),
            GateScreen("lessons-map", "com-progresso", link("lessons"), lessonsDone = 3, journey = PROGRESS_JOURNEY),
        )
        deep("intro-video", "lessons/1")
        deep("first-steps", "lessons/first-steps")
        add(
            GateScreen("trail-sarah", "vazio", link("lessons/trail")),
            GateScreen("trail-sarah", "com-progresso", link("lessons/trail"), lessonsDone = 6, journey = PROGRESS_JOURNEY),
        )
        add(
            GateScreen("trail-raffi", "bloqueada", link("lessons/trail/raffi")),
            GateScreen("trail-raffi", "aberta", link("lessons/trail/raffi"), lessonsDone = 15, journey = PROGRESS_JOURNEY),
        )
        add(GateScreen("play-lesson", "sem-dica", full(Destination.PlayLesson(1)), board = true) { f -> check(f.startTrailPuzzle(TutorLessons.SARAH.lessons[0], TutorLessons.SARAH)) })
        add(GateScreen("lesson-complete", "conclusao", direct = { LessonCompleteScreen("Lição 2", EloChange(612, 622, false), "Lição 3 liberada", onContinue = {}) }))
        add(GateScreen("exam", "abertura-da-prova", direct = { IntroFrame(checkNotNull(Roster.byId("sarah")), IntroTimeline().stateAt(4000), false, {}) }))

        add(
            GateScreen("academy", "boas-vindas", link("academy"), modal = true),
            GateScreen("academy", "continuar", link("academy"), taps = listOf("Entendi")),
        )
        deep("openings-list", "academy/openings")
        deep("tactics-hub", "academy/tactics")
        add(GateScreen("tactics-theme", "tema-fork", link("academy/fork"), board = true))
        add(GateScreen("tactics-daily", "desafio-do-dia", link("academy/daily"), board = true))
        add(GateScreen("tactics-cycle", "ciclo", link("academy/cycle"), board = true))
        deep("area-middlegame", "academy/area/middlegame")
        deep("area-endgames", "academy/area/endgames")

        add(
            GateScreen("collectibles", "vazio", link("collectibles")),
            GateScreen("collectibles", "com-progresso", link("collectibles"), journey = PROGRESS_JOURNEY),
        )
        deep("tutor-boards", "collectibles/boards")
        add(GateScreen("collectible-detail", "conquistada", direct = {
            CollectibleDetail(collectibles(PROGRESS_JOURNEY).first { it.opponentId == "sarah" }, 12, onBack = {}, modifier = Modifier)
        }))
    }
}

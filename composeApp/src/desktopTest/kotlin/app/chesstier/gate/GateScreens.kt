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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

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
    /** The state the print must show before it is taken (AC-REL-09): the gate waits for it, never for a time. */
    val reaches: Reach? = null,
    val setup: suspend (TrainingFacade) -> Unit = {},
)

private const val REPLY_TIMEOUT_MS = 120_000L

/** Final state of a game print: moves played (both sides), the board placement (FEN field 1) and the coach's balloon. */
internal class Reach(val moves: Int, val placement: String, val bubble: String) {
    fun reachedBy(f: TrainingFacade) = f.moves.value.size == moves && f.placement.value == placement && f.coachText.value.contains(bubble)
    fun describe(f: TrainingFacade) = "lances=${f.moves.value.size}/$moves placement=${f.placement.value} (esperado $placement) balão=\"${f.coachText.value}\" (esperado conter \"$bubble\")"
}

/** 1.e4 d6 2.Nf3 Nf6 with the embedded book: the opponent's replies are stable (#741) and the coach leaves the theory. */
internal val SCHOLAR_REACH = Reach(4, "rnbqkb1r/ppp1pppp/3p1n2/8/4P3/5N2/PPPP1PPP/RNBQKB1R", "Saímos da teoria")

internal val PROGRESS_JOURNEY = JourneyProgress(
    listOf(FloorProgress.Won, FloorProgress.Unlocked) + List(Roster.FLOORS - 2) { FloorProgress.Locked },
    mapOf("sarah" to Conquest("2026-11-16T10:00:00Z", 1180)),
)

private const val SCHOLAR_MATE_IN_ONE = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
/** 1.e4 d6 2.Nf3 Nf6 jogado por script (o motor responde do script): a partida livre do gate, sem depender do motor. */
private val FREE_SCRIPTED = app.chesstier.game.FreeMatchSetup(
    app.chesstier.engine.EngineKind.STOCKFISH, 1500, app.chesstier.game.FreeMatchColor.WHITE, app.chesstier.journey.CommonBoardSet.CLASSICO,
    script = listOf("e2e4", "d7d6", "g1f3", "g8f6"),
)
/** Sem balão esperado: o Jogo livre não tem tutor (AC-JOG-12), só os lances e o tabuleiro. */
private val FREE_REACH = Reach(4, "rnbqkb1r/ppp1pppp/3p1n2/8/4P3/5N2/PPPP1PPP/RNBQKB1R", "")

private const val START_PLACEMENT_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/** AC-REV-11 (#772): the player's reply that let the opponent's loose bishop go, with the "chance perdida" line and only the player's arrows. */
private fun TrainingFacade.openMissedChanceReview() {
    val moment = app.chesstier.review.KeyMoment(
        ply = 5, san = "Bb5", uci = "f1b5", byPlayer = true, fenBefore = "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3",
        bestUci = "f3e5", bestSan = "Nxe5", quality = "MISTAKE", playerWinBefore = 70.0, playerWinAfter = 48.0,
        missedChance = app.chesstier.review.MissedChance("Bc5", "f8c5", "BISHOP"),
    )
    openReview(app.chesstier.data.GameRecord(id = "gate-chance", result = "0-1", keyMoments = listOf(moment)))
}

/** AC-REV-12 (#831): the player's reply that punished the opponent's loose bishop, with the "chance aproveitada" line. */
private fun TrainingFacade.openSeizedChanceReview() {
    val moment = app.chesstier.review.KeyMoment(
        ply = 5, san = "Nxe5", uci = "f3e5", byPlayer = true, fenBefore = "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3",
        bestUci = "f3e5", bestSan = "Nxe5", quality = "GOOD", playerWinBefore = 70.0, playerWinAfter = 72.0,
        seizedChance = app.chesstier.review.MissedChance("Bc5", "f8c5", "BISHOP"),
    )
    openReview(app.chesstier.data.GameRecord(id = "gate-seized", result = "1-0", keyMoments = listOf(moment)))
}

/** Three mistakes in two themes, for the Treino livre theme list (AC-TRE-16). */
private fun TrainingFacade.openHangingReview() {
    val moment = app.chesstier.review.KeyMoment(
        ply = 5, san = "Bb5", uci = "f1b5", byPlayer = true, fenBefore = "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3",
        bestUci = "f1c4", bestSan = "Bc4", quality = "MISTAKE", playerWinBefore = 55.0, playerWinAfter = 38.0, conceptIds = listOf("hangs_piece"),
    )
    openReview(app.chesstier.data.GameRecord(id = "gate", result = "0-1", keyMoments = listOf(moment)))
}

private fun TrainingFacade.seedThemedMistakes() {
    reportMistake(MistakeOrigin.PUZZLE, SCHOLAR_MATE_IN_ONE, "h5f7", "", "Mate em 1")
    reportMistake(MistakeOrigin.PUZZLE, START_PLACEMENT_FEN, "e2e4", "", "Garfo")
    reportMistake(MistakeOrigin.PUZZLE, START_PLACEMENT_FEN, "d2d4", "", "Garfo")
}

/** The screens of `docs/qa/mapa-de-telas.json` and their relevant states. Every id of the map must be here (see [PrintGateMapTest]). */
internal object GateScreens {
    private fun link(target: String) = checkNotNull(LaunchTarget.resolve(target)) { "deeplink $target não resolve" }
    private fun full(d: Destination.FullScreen) = BackStack(screens = listOf(d))
    /** Each move waits for the opponent's reply (the move list grows by two) before the next one: no move is played over a pending reply. */
    private suspend fun TrainingFacade.playAndAwaitReply(uci: String, plies: Int) {
        simulateUci(uci)
        withTimeout(REPLY_TIMEOUT_MS) { moves.first { it.size >= plies } }
    }
    private val scholarOpening: suspend (TrainingFacade) -> Unit = {
        it.startGame(PlayerColor.WHITE); it.playAndAwaitReply("e2e4", 2); it.playAndAwaitReply("g1f3", 4)
    }

    /**
     * Same print as free-play/com-partida, but the moves arrive [lateMs] after the screen is up, off the main thread, as on a loaded
     * runner (AC-REL-09). The print must still be the one with the moves applied: it is the regression test of the wait.
     */
    fun lateScholarOpening(lateMs: Long) = GateScreen(
        "free-play", "com-partida", link("free-play"), awaitsOpponent = true, reaches = SCHOLAR_REACH,
        setup = { f ->
            f.startGame(PlayerColor.WHITE)
            @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
            kotlinx.coroutines.GlobalScope.launch { delay(lateMs); f.playAndAwaitReply("e2e4", 2); f.playAndAwaitReply("g1f3", 4) }
        },
    )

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
        // Ajuda e documentação (#695, AC-LAY-15) entrou no mapa; sem esta linha o gate falha com "Key help is missing".
        deep("help", "help")
        // Meu progresso (#60) entrou na main depois do mapa do gate; sem esta linha o PrintGateMapTest reprova.
        add(
            GateScreen("progress", "sem-progresso", link("progress")),
            GateScreen("progress", "com-progresso", link("progress"), lessonsDone = 3, journey = PROGRESS_JOURNEY),
        )

        // AC-PAR-06, AC-PAR-07: the empty history opens by its deeplink; the one with games and the replay are composed with a fixed day.
        add(
            GateScreen("match-history", "vazio", link("history")),
            GateScreen("match-history", "com-partidas", direct = { GateEngagement.History() }),
        )
        add(GateScreen("match-replay", "partida", direct = { GateEngagement.Replay() }))

        deep("free-play", "free-play", extra = listOf(GateScreen("free-play", "com-partida", link("free-play"), setup = scholarOpening, awaitsOpponent = true, reaches = SCHOLAR_REACH)))
        // AC-JOG-13 (#790 fase 2): "Começar a partida" abre a bottom sheet; Sarah (vídeo visto) e Raffi (vídeo visto) já foram apresentados.
        deep(
            "free-setup", "free-play/setup",
            extra = listOf(
                GateScreen("free-setup", "escolher-adversario", link("free-play/setup"), taps = listOf("Começar a partida"), modal = true) {
                    it.markIntroVideoSeen("sarah"); it.markIntroVideoSeen("raffi")
                },
            ),
        )
        add(
            // AC-JOG-12: partida livre de verdade (script fixo), sem tutor: sem busto nem balão; o balão longo deixou de existir aqui.
            GateScreen("free-match", "com-lances", full(Destination.Match()), board = true, setup = { it.beginFreeMatch(FREE_SCRIPTED) }, awaitsOpponent = true, reaches = FREE_REACH),
            // AC-REV-10 (#771): the review of a key moment offers "Ver lição: <tema>" next to the reasons that showed up.
            GateScreen("free-match", "revisao-com-licao", full(Destination.Match()), board = true, setup = { it.openHangingReview() }),
            // AC-REV-11 (#772): key moments are the player's only; the opponent's slip shows as "chance perdida" on the player's next move.
            GateScreen("free-match", "revisao-chance-perdida", full(Destination.Match()), board = true, setup = { it.openMissedChanceReview() }),
            // AC-REV-12 (#831): a game with only the opponent's mistakes reviews the chances the player seized.
            GateScreen("free-match", "revisao-chance-aproveitada", full(Destination.Match()), board = true, setup = { it.openSeizedChanceReview() }),
        )
        add(
            GateScreen("mistake-review", "vazio", link("free-play/review")),
            // AC-TRE-16 (#694): the list of themes comes first; "Revisar tudo" opens the position.
            GateScreen("mistake-review", "por-tema", link("free-play/review")) { it.seedThemedMistakes() },
            GateScreen("mistake-review", "com-posicao", link("free-play/review"), board = true, taps = listOf("Revisar tudo (3)")) { it.seedThemedMistakes() },
        )

        // AC-TRE-19/20 (#951): o Treino de hoje, em sessão e já concluído (conclusão sem animação, o quadro final).
        add(
            GateScreen("today-workout", "sessao", link("today")) {
                it.seedThemedMistakes(); it.engagement.startWorkout(it.todayPlan("gate"))
            },
            GateScreen("today-workout", "concluido", link("today")) {
                it.engagement.startWorkout(app.chesstier.engagement.WorkoutPlan(null, "gate", null)); it.engagement.stepDone(app.chesstier.engagement.StepKind.PUZZLE)
            },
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
        deep("tutor-videos", "collectibles/videos")
        add(GateScreen("collectible-detail", "conquistada", direct = {
            CollectibleDetail(collectibles(PROGRESS_JOURNEY).first { it.opponentId == "sarah" }, 12, onBack = {}, modifier = Modifier)
        }))
    }
}

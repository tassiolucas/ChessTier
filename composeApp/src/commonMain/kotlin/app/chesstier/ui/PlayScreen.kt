package app.chesstier.ui

import app.chesstier.review.ChanceGain
import app.chesstier.ui.kit.DsButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.alpha
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade
import app.chesstier.badge.BadgeEvent
import app.chesstier.board.BoardPhase
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.NotationFocus
import app.chesstier.chess.NotationTarget
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.chess.detectStartingOrientation
import app.chesstier.chess.rotatePlacement180
import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.TeachMode
import app.chesstier.glossary.Glossary
import app.chesstier.game.GameOutcome
import app.chesstier.game.PlayerColor
import app.chesstier.journey.Roster
import app.chesstier.match.HistoryCursor
import app.chesstier.match.MatchPose
import app.chesstier.match.MatchUiState
import app.chesstier.match.placementAtPly
import app.chesstier.match.placementsAlong
import app.chesstier.resources.Res
import app.chesstier.resources.match_plate_academy
import app.chesstier.resources.match_plate_free
import app.chesstier.ui.match.OpeningStrip
import app.chesstier.resources.match_review_moment
import app.chesstier.resources.match_review_previous
import app.chesstier.resources.match_review_next
import app.chesstier.resources.match_review_close
import app.chesstier.resources.match_review_engine
import app.chesstier.resources.match_review_chance
import app.chesstier.resources.match_review_chance_best
import app.chesstier.resources.match_review_chance_piece
import app.chesstier.resources.match_review_chance_piece_best
import app.chesstier.resources.match_review_chance_mate
import app.chesstier.resources.match_review_chance_material
import app.chesstier.resources.match_review_seized_mate
import app.chesstier.resources.match_review_seized_piece
import app.chesstier.resources.match_review_seized_material
import app.chesstier.resources.match_review_seized_best
import app.chesstier.resources.match_review_seized
import app.chesstier.resources.review_analysis_retry
import app.chesstier.resources.review_analysis_unavailable
import app.chesstier.resources.review_clean_game
import app.chesstier.resources.match_review_punish
import app.chesstier.resources.match_review_win
import app.chesstier.resources.match_review_open
import app.chesstier.resources.match_review_open_free
import app.chesstier.resources.match_engine_name
import app.chesstier.resources.allStringResources
import androidx.compose.foundation.background
import app.chesstier.resources.match_tier_up_title
import app.chesstier.resources.match_tier_up_body
import app.chesstier.resources.match_continue
import app.chesstier.resources.match_intro_title
import app.chesstier.resources.match_intro_coach_comments
import app.chesstier.resources.match_intro_menu
import app.chesstier.resources.match_intro_good_luck
import app.chesstier.resources.match_intro_start
import app.chesstier.resources.match_game_over_title
import app.chesstier.resources.match_menu_tab_game
import app.chesstier.resources.match_menu_tab_coach
import app.chesstier.resources.match_menu_new_game
import app.chesstier.resources.match_menu_default_device
import app.chesstier.resources.match_menu_teach_title
import app.chesstier.resources.match_menu_coach_lines
import app.chesstier.resources.match_menu_lessons
import app.chesstier.resources.match_coach_history_title
import app.chesstier.resources.settings_coach_comments_title
import app.chesstier.resources.settings_coach_comments_auto
import app.chesstier.resources.settings_coach_comments_auto_desc
import app.chesstier.resources.settings_coach_comments_low
import app.chesstier.resources.settings_coach_comments_normal
import app.chesstier.resources.settings_coach_comments_high
import app.chesstier.resources.settings_coach_comments_low_desc
import app.chesstier.resources.settings_coach_comments_normal_desc
import app.chesstier.resources.settings_coach_comments_high_desc
import app.chesstier.resources.match_teach_always
import app.chesstier.resources.match_teach_blunders
import app.chesstier.resources.match_teach_never
import app.chesstier.resources.match_bubble_idle
import app.chesstier.resources.match_bubble_review
import app.chesstier.game.OpponentPace
import app.chesstier.resources.match_bubble_thinking
import app.chesstier.resources.match_menu_pace
import app.chesstier.resources.match_menu_pace_fast
import app.chesstier.resources.match_menu_pace_normal
import app.chesstier.resources.match_menu_pace_slow
import app.chesstier.resources.match_menu_board_screen
import app.chesstier.resources.match_menu_close
import app.chesstier.resources.match_menu_connect
import app.chesstier.resources.match_menu_connect_note
import app.chesstier.resources.match_menu_disconnect
import app.chesstier.resources.match_menu_hint
import app.chesstier.resources.match_menu_resign
import app.chesstier.resources.match_menu_resign_confirm
import app.chesstier.resources.match_menu_board
import app.chesstier.resources.match_menu_takeback
import app.chesstier.resources.match_menu_title
import app.chesstier.resources.match_menu_voice_off
import app.chesstier.resources.match_menu_voice_on
import app.chesstier.resources.match_menu_voice_unavailable
import app.chesstier.resources.match_new_black
import app.chesstier.resources.match_new_white
import app.chesstier.resources.match_viewing_history
import app.chesstier.resources.match_challenge_notice
import app.chesstier.resources.match_free_notice
import app.chesstier.ui.match.MatchContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val CLOCK_POLL_MS = 250L
/**
 * Cabeçalho e aviso de primeira partida (#677, AC-JOG-11): só a partida da história tem "ANDAR n" e o aviso "Primeira partida".
 * A livre nunca soma partida jogada, então o aviso voltaria a cada abertura.
 */
object MatchPlate {
    enum class Kind { Floor, Academy, Free }

    fun of(openingBook: Boolean, free: Boolean): Kind = when {
        openingBook -> Kind.Academy
        free -> Kind.Free
        else -> Kind.Floor
    }

    fun introShown(requested: Boolean, free: Boolean): Boolean = requested && !free
}

/** Notice shown before the first move: the journey challenge text, or the Jogo livre one (fixed Elo, no floor to win) when the opponent was picked in the free-play sheet (AC-JOG-13). */
object MatchNotice {
    enum class Kind { None, Challenge, Free }

    fun of(opponentId: String?, free: Boolean, gameActive: Boolean, noMoves: Boolean): Kind = when {
        opponentId == null || !gameActive || !noMoves -> Kind.None
        free -> Kind.Free
        else -> Kind.Challenge
    }
}

private const val DEFAULT_CLOCK_MS = 600_000L

@Composable
fun PlayScreen(
    facade: TrainingFacade,
    onConnectBoard: () -> Unit,
    showIntro: Boolean,
    onIntroDismissed: () -> Unit,
    onBack: () -> Unit,
    /** Opens the lessons library ("Aulas" in the menu, "Ver aula" in a glossary card). */
    onOpenLessons: () -> Unit = {},
    /** Floor opponent of this match; null falls back to the opponent of the current journey floor. */
    opponentId: String? = null,
    initialBadge: BadgeEvent? = null,
    /** Opens the board picker ("Tabuleiro" in the options menu). */
    onOpenBoardPicker: () -> Unit = {},
    /** Opens an Academia item from the review's "Ver lição" button (#771). */
    onOpenAcademy: (app.chesstier.navigation.Destination.FullScreen) -> Unit = {},
) {
    val feed by facade.coachFeed.collectAsState()
    val speechCue by facade.speechCue.collectAsState()
    val speechWaiting by facade.speechWaiting.collectAsState()
    val showAllAtOnce = facade.profile.collectAsState().value.showFullTextAtOnce
    // Leaving the screen (Voltar) ends the review: the current line stops and the pending scene → why → lesson never plays over another screen.
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { facade.closeReview() } }
    val coachDetail by facade.coachDetail.collectAsState()
    val engineNotice by facade.engineNotice.collectAsState()
    val placement by facade.placement.collectAsState()
    val userColor by facade.userColor.collectAsState()
    val highlight by facade.highlight.collectAsState()
    val gameOrientation by facade.orientation.collectAsState()
    val moves by facade.moves.collectAsState()
    val fen by facade.fen.collectAsState()
    val gameActive by facade.gameActive.collectAsState()
    val gameOver by facade.gameOver.collectAsState()
    val resident by facade.resident.collectAsState()
    val screenMode by facade.screenMode.collectAsState()
    val arrangeMarks by facade.arrangeMarks.collectAsState()
    val teaching by facade.teaching.collectAsState()
    val swap by facade.swap.collectAsState()
    val review by facade.review.collectAsState()
    val reviewScript by facade.reviewScript.collectAsState()
    val lastReview by facade.lastReview.collectAsState()
    val journey by facade.journey.collectAsState()
    val orientation = gameOrientation ?: placement?.let(::detectStartingOrientation)
    val scope = rememberCoroutineScope()

    var menuOpen by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var glossaryTerm by remember { mutableStateOf<String?>(null) }
    // What a tap on notation in the bubble points at; it fades out on its own.
    var notationFocus by remember { mutableStateOf<NotationFocus?>(null) }
    val notationArrow = (notationFocus as? NotationFocus.Move)
        ?.let { listOf(BoardArrow(it.from, it.to, ArrowStyle.HINT)) }.orEmpty()
    LaunchedEffect(notationFocus) { if (notationFocus != null) { delay(NOTATION_FOCUS_MS); notationFocus = null } }
    var badge by remember { mutableStateOf(initialBadge) }
    var storedCursor by remember { mutableStateOf(HistoryCursor()) }
    // Aligned with the move list in the same composition: the effect below runs one frame late, and a stale
    // cursor over a shorter list (new game, take back) made the move bar throw.
    val cursor = storedCursor.withMoveCount(moves.size)
    var whiteMs by remember { mutableStateOf(DEFAULT_CLOCK_MS) }
    var blackMs by remember { mutableStateOf(DEFAULT_CLOCK_MS) }
    LaunchedEffect(facade) { facade.badges.collect { badge = it } }
    LaunchedEffect(moves.size) { storedCursor = cursor }
    // #773: a jump through the history walks every ply in between (fast, then slowing down); the board follows [walk], the move bar too.
    val positions = remember(moves) { placementsAlong(moves) }
    val walk = rememberHistoryWalk(cursor.shownPly, if (positions != null) moves.size else cursor.shownPly)
    val reviewWalk = rememberHistoryWalk(review?.shownPly ?: 0, review?.let { if (it.positions != null) it.review else it.index to it.review })
    LaunchedEffect(facade) {
        while (true) {
            facade.checkFlag()
            whiteMs = facade.remainingMs(PlayerColor.WHITE) ?: DEFAULT_CLOCK_MS
            blackMs = facade.remainingMs(PlayerColor.BLACK) ?: DEFAULT_CLOCK_MS
            delay(CLOCK_POLL_MS)
        }
    }

    // Opens with the last game (or the start position, never empty).
    LaunchedEffect(Unit) {
        facade.restoreLastSession()
        // A challenge or proof starts its own game: the board must be playable without the menu.
        facade.startMarkedGame(opponentId)
    }

    // O relógio não anda por trás do diálogo "Primeira partida": para enquanto ele cobre a tela, volta ao "Começar" (#625).
    var pausedForIntro by remember { mutableStateOf(false) }
    LaunchedEffect(showIntro, gameActive) {
        val intro = MatchPlate.introShown(showIntro, facade.inFreeMatch)
        if (intro && gameActive) { facade.pauseGame(); pausedForIntro = true }
        else if (!intro && pausedForIntro) { pausedForIntro = false; facade.resumeGame() }
    }

    val game = remember(fen) { fen?.let { runCatching { ChessGame.fromFen(it) }.getOrNull() } }
    val checkSquare = remember(game) {
        game?.takeIf { it.inCheck() }?.let { g ->
            val king = if (g.sideToMove == 'w') 'K' else 'k'
            ('a'..'h').flatMap { f -> (1..8).map { "$f$it" } }.firstOrNull { g.pieceAt(it) == king }
        }
    }

    val promotion = remember { PromotionFlow() }
    // A new position (or a turn that is no longer ours) closes a stale picker.
    LaunchedEffect(fen) { promotion.cancel() }

    // Board interaction: only on the live position, on the player's turn (drag, or tap piece then target).
    val interaction = remember(game, screenMode, gameActive, userColor, cursor.isLive, walk.atRest) {
        val g = game
        val myTurn = g != null && userColor != null &&
            (g.sideToMove == 'w') == (userColor == PlayerColor.WHITE)
        if (!cursor.isLive || !walk.atRest || !screenMode || !gameActive || g == null || !myTurn) {
            null
        } else {
            val legal = g.legalMoves()
            BoardInteraction(
                canPick = { sq -> legal.any { it.from == sq } },
                targetsFrom = { sq -> legal.filter { it.from == sq }.map { it.to }.toSet() },
                onMove = { from, to ->
                    val choices = g.promotionChoices(from, to)
                    if (choices.isNotEmpty()) {
                        promotion.begin(PromotionRequest(from, to, choices, white = g.sideToMove == 'w'))
                    } else {
                        legal.firstOrNull { it.from == from && it.to == to }
                            ?.let { move -> scope.launch { facade.simulateUci(move.uci()) } }
                    }
                },
            )
        }
    }

    // "Sit in my seat" (#64): the move is made on screen even with a Chessnut, and is judged apart from the game.
    val swapFen = swap?.challenge?.fen
    val swapInput = remember(swapFen) {
        swapFen?.let { f ->
            swapInteraction(
                f,
                onMove = { uci -> facade.swapMove(uci) },
                onPromotion = { from, to, choices ->
                    val white = runCatching { ChessGame.fromFen(f).sideToMove == 'w' }.getOrDefault(true)
                    promotion.begin(PromotionRequest(from, to, choices, white = white))
                },
            )
        }
    }

    val opponent = Roster.byId(opponentId.orEmpty())
        ?: Roster.all.firstOrNull { it.floor == journey.currentFloor }
        ?: Roster.all.first()
    val color = userColor ?: PlayerColor.WHITE
    val rv = review
    // AC-REV-13: na revisão de uma partida do histórico o placar é o dela, não o da partida que ficou na sessão.
    val shownOutcome = gameOver?.let { rv?.outcome ?: it }
    // AC-JOG-12: o Jogo livre (e a revisão dele) não tem tutor: só o tabuleiro e o motor.
    val lastReviewTutorless by facade.lastReviewTutorless.collectAsState()
    val tutorless = facade.tutorlessGame || rv?.tutorless == true || (!gameActive && lastReview != null && lastReviewTutorless)
    val shownName = if (tutorless) stringResource(Res.string.match_engine_name) else opponent.name
    val playedUci by facade.playedUci.collectAsState()
    val bookTrail = remember(playedUci, facade.inOpeningBookMatch) { facade.bookTrail(playedUci) }
    val face by facade.expression.collectAsState()
    val state = MatchUiState.of(opponent.floor, shownName, color, gameActive, fen, whiteMs, blackMs, moves, reviewing = rv != null).copy(expression = face)
    // The engine thinking is the base face of the tutor (#622).
    LaunchedEffect(state.pose) { facade.onOpponentThinking(state.pose == MatchPose.Thinking) }
    val history = remember(moves, positions, walk.shown, cursor.isLive, cursor.viewed) {
        val ply = if (positions != null) walk.shown else cursor.shownPly
        val past = !(cursor.isLive && ply == moves.size)
        if (past) (positions?.getOrNull(ply) ?: cursor.viewed?.let { placementAtPly(moves, it) }) else null
    }?.let { if (orientation == BoardOrientation.Rotated) rotatePlacement180(it) else it }
    // The review walks from one key moment to the next through the moves of the game; without them (or if they do not match) it jumps.
    val reviewPlacement = rv?.let { r -> r.positions?.getOrNull(reviewWalk.shown) ?: r.placement }
    val boardSlideMs = if (rv != null) reviewWalk.slideMs else walk.slideMs
    // Marked terms ([[term]]) stay in the text: the bubble underlines them and opens the glossary.
    val spoken = feed.firstOrNull()
    val noticeKind = MatchNotice.of(opponentId, facade.inFreeMatch, gameActive, moves.isEmpty())
    val bubble = when {
        !cursor.isLive -> stringResource(Res.string.match_viewing_history)
        // AC-REV-13: na revisão o balão é só o que a revisão diz; nunca o "Sua vez." de partida em andamento.
        rv != null -> app.chesstier.review.ReviewBubble.text(reviewScript, stringResource(Res.string.match_bubble_review))
        // The first speech waits up to 4 s for a cold voice pack: show "thinking" instead of a stale balloon (#657).
        speechWaiting -> stringResource(Res.string.match_bubble_thinking)
        // Before the first move of a challenge or proof game: who, which level, and that the strength adapts.
        noticeKind == MatchNotice.Kind.Free -> stringResource(Res.string.match_free_notice, opponent.name, facade.freeElo ?: opponent.eloMin)
        noticeKind == MatchNotice.Kind.Challenge ->
            stringResource(Res.string.match_challenge_notice, opponent.name, opponent.eloMin, opponent.eloMax)
        spoken != null -> spoken
        state.pose == MatchPose.Thinking -> stringResource(Res.string.match_bubble_thinking)
        else -> stringResource(Res.string.match_bubble_idle)
    }

    MatchContent(
        state = state,
        bubblePages = listOf(bubble),
        speechCue = speechCue,
        showAllAtOnce = showAllAtOnce,
        cursor = cursor,
        barPly = walk.shown,
        gameOver = gameOver != null,
        withTutor = !tutorless,
        onBack = onBack,
        onMenu = { menuOpen = true },
        onNavigate = { ply -> storedCursor = cursor.navigateTo(ply) },
        onTermClick = { glossaryTerm = it },
        onBubbleTap = { historyOpen = true },
        onNotationTap = { token -> notationFocus = NotationTarget.resolve(token, fen) },
        plate = when (MatchPlate.of(facade.inOpeningBookMatch, facade.inFreeMatch)) {
            MatchPlate.Kind.Academy -> stringResource(Res.string.match_plate_academy)
            MatchPlate.Kind.Free -> stringResource(Res.string.match_plate_free)
            MatchPlate.Kind.Floor -> null
        },
        underBubble = {
            // All that comes with the speech lives in the fixed Sarah area, never above the board (#647): the silent detail (square and piece, #627). No lesson button during the match (#771).
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                engineNotice?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support), modifier = Modifier.testTag("engine-notice")) }
                if (cursor.isLive) coachDetail?.let { Text(it, style = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support), modifier = Modifier.testTag("coach-detail")) }
            }
        },
        aboveBoard = {
            if (facade.inOpeningBookMatch) OpeningStrip(bookTrail)
            resident?.let { ResidentBadge(it, playerScore = shownOutcome?.let { o -> app.chesstier.data.playerScore(o.result, (userColor ?: app.chesstier.game.PlayerColor.WHITE).name.lowercase()) }, finished = shownOutcome != null) }
            if (rv != null) {
                // Review: walks the key moments (read only).
                Text(
                    stringResource(Res.string.match_review_moment, rv.index + 1, rv.review.moments.size, rv.moment.label),
                    style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.support),
                )
                // Detalhe silencioso (#578): nunca é falado; as setas âmbar e verde estão no tabuleiro.
                val detail = rv.detail
                ReviewDetailCard(detail)
                // "Ver lição: <tema>" dos motivos e erros do momento (AC-REV-10, #771); a revisão fica aberta para a volta.
                for (lesson in app.chesstier.review.ReviewLessons.chipsFor(rv.moment)) {
                    DsButton(lesson.label, { facade.openLessonFromReview(); onOpenAcademy(lesson.destination) }, Modifier.fillMaxWidth().testTag("review-lesson"))
                }
                ReviewButtons(rv.hasPrevious, rv.hasNext, onPrevious = { facade.reviewStep(-1) }, onNext = { facade.reviewStep(1) }, onClose = { facade.closeReview() })
            } else if (!gameActive && teaching == null && lastReview?.moments?.isNotEmpty() == true) {
                DsButton(if (tutorless) stringResource(Res.string.match_review_open_free) else stringResource(Res.string.match_review_open, LocalCoach.current.withArticle), { facade.openReview() }, Modifier.fillMaxWidth())
            } else if (!gameActive && teaching == null && lastReview != null) {
                if (lastReview?.analysisAvailable == false) {
                    // #834: sem análise do motor não dá para dizer que a partida foi limpa: avisa e oferece tentar de novo.
                    Text(stringResource(Res.string.review_analysis_unavailable), style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support), modifier = Modifier.testTag("review-analysis-unavailable"))
                    DsButton(stringResource(Res.string.review_analysis_retry), { scope.launch { facade.retryReviewAnalysis() } }, Modifier.fillMaxWidth().testTag("review-analysis-retry"))
                } else {
                    // #831: partida limpa, nada a revisar: diz isso em vez de omitir o botão sem explicação.
                    Text(stringResource(Res.string.review_clean_game), style = MaterialTheme.typography.bodyMedium.copy(color = ChessTier.colors.support), modifier = Modifier.testTag("review-clean-game"))
                }
            }
            swap?.let {
                SwapBanner(
                    onTakeback = { facade.leaveSwap(app.chesstier.coach.director.TeachingChoice.TAKEBACK) },
                    onContinue = { facade.leaveSwap(app.chesstier.coach.director.TeachingChoice.CONTINUE) },
                )
            }
            shownOutcome?.let { outcome -> GameOverBar(outcome, onNewGame = { c -> scope.launch { facade.startGame(c, opponentId) } }) }
        },
        inPlaceOfMoveBar = teaching.takeIf { swap == null }?.let { moment ->
            {
                // Under the board, where the move bar was: the choice after a mistake never pushes the board off the screen (#647).
                TeachingChoiceRow(moment.options) { facade.resolveTeaching(it) }
            }
        },
    ) {
        Box(Modifier.board().testTag("play-board")) {
            androidx.compose.runtime.CompositionLocalProvider(LocalSlideMs provides boardSlideMs) {
            ChessBoardView(
                placement = reviewPlacement?.let { p -> if (orientation == BoardOrientation.Rotated) rotatePlacement180(p) else p }
                    ?: history ?: placement,
                userColor = rv?.userColor ?: swap?.challenge?.solver?.let { if (it == app.chesstier.analysis.Side.BLACK) PlayerColor.BLACK else PlayerColor.WHITE } ?: userColor,
                orientation = orientation,
                highlight = if (rv != null || !cursor.isLive || !walk.atRest) null else highlight,
                checkSquare = if (cursor.isLive && walk.atRest) checkSquare else null,
                interaction = boardInput(interaction, swapInput, swapOpen = swap != null, teaching = teaching != null, reviewing = rv != null),
                arrows = rv?.let { if (reviewWalk.atRest) it.arrows else emptyList() } ?: teaching?.arrows ?: notationArrow,
                flashSquares = (notationFocus as? NotationFocus.Square)?.let { setOf(it.square) }.orEmpty(),
                arrangeMarks = if (rv == null) arrangeMarks else emptySet(),
                modifier = Modifier.fillMaxWidth(),
            )
            }
            promotion.pending?.let { request ->
                // Matches the board's size: the scrim fills the Box that wraps it.
                PromotionPicker(
                    request,
                    onPick = { piece -> promotion.pick(piece)?.let { m -> if (swap != null) facade.swapMove(m.uci()) else scope.launch { facade.simulateUci(m.uci()) } } },
                    onCancel = promotion::cancel,
                    modifier = Modifier.matchParentSize(),
                )
            }
            // Concept seal over the board; does not capture touches.
            ConceptBadgeOverlay(
                event = badge,
                flip = userColor == PlayerColor.BLACK,
                modifier = Modifier.matchParentSize(),
                onFinished = { badge = null },
            )
        }
    }

    val tierUp by facade.tierUp.collectAsState()
    tierUp?.let { tier ->
        PaperDialog(title = stringResource(Res.string.match_tier_up_title), onDismiss = { facade.dismissTierUp() }) {
            Text(tier.title, style = MaterialTheme.typography.displaySmall.copy(color = ChessTier.colors.accent))
            Text(
                stringResource(Res.string.match_tier_up_body, tier.title),
                style = MaterialTheme.typography.bodyLarge,
            )
            DsButton(stringResource(Res.string.match_continue), { facade.dismissTierUp() }, Modifier.fillMaxWidth(), primary = true)
        }
    }
    if (menuOpen) {
        GameMenu(
            facade = facade,
            scope = scope,
            inGame = gameActive && teaching == null,
            onConnectBoard = onConnectBoard,
            opponentId = opponentId,
            onCoachLines = { historyOpen = true },
            onLessons = onOpenLessons,
            onBoardPicker = onOpenBoardPicker,
            onDismiss = { menuOpen = false },
        )
    }
    glossaryTerm?.let { term ->
        Glossary.find(term)?.let { entry ->
            GlossaryCard(
                entry = entry,
                onDismiss = { glossaryTerm = null },
                onOpenLesson = { glossaryTerm = null; onOpenLessons() },
            )
        }
    }
    if (historyOpen) {
        PaperDialog(title = stringResource(Res.string.match_coach_history_title, LocalCoach.current.trainerOf), onDismiss = { historyOpen = false }) {
            CoachFeed(feed, Modifier.fillMaxWidth().height(320.dp), onTermClick = { historyOpen = false; glossaryTerm = it })
            DsButton(stringResource(Res.string.match_menu_close), { historyOpen = false }, Modifier.fillMaxWidth())
        }
    }
    if (MatchPlate.introShown(showIntro, facade.inFreeMatch)) {
        PaperDialog(title = stringResource(Res.string.match_intro_title), onDismiss = onIntroDismissed) {
            Text(
                stringResource(Res.string.match_intro_coach_comments, LocalCoach.current.withArticleCap),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                stringResource(Res.string.match_intro_menu),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(stringResource(Res.string.match_intro_good_luck), style = MaterialTheme.typography.bodyLarge)
            DsButton(stringResource(Res.string.match_intro_start), onIntroDismissed, Modifier.fillMaxWidth(), primary = true)
        }
    }
}

/** Game end on display: the result and the color choice for the next game, right above the board. */
@Composable
internal fun GameOverBar(outcome: GameOutcome, onNewGame: (PlayerColor) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            listOfNotNull(stringResource(Res.string.match_game_over_title), outcome.result, outcome.reason).joinToString(" · "),
            style = MaterialTheme.typography.titleMedium,
        )
        NewGameButtons(onNewGame)
    }
}

@Composable
private fun NewGameButtons(onNewGame: (PlayerColor) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DsButton(stringResource(Res.string.match_new_white), { onNewGame(PlayerColor.WHITE) }, Modifier.weight(1f), primary = true)
        DsButton(stringResource(Res.string.match_new_black), { onNewGame(PlayerColor.BLACK) }, Modifier.weight(1f), primary = true)
    }
}

/** The "⋯" menu: everything that left the match screen (new game, hint, take back, Chessnut, voice, coach). */
@Composable
private fun GameMenu(
    facade: TrainingFacade,
    scope: kotlinx.coroutines.CoroutineScope,
    inGame: Boolean,
    onConnectBoard: () -> Unit,
    opponentId: String?,
    onCoachLines: () -> Unit,
    onLessons: () -> Unit,
    onBoardPicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    CardDialog(title = stringResource(Res.string.match_menu_title), onDismiss = onDismiss) {
        GameMenuContent(facade, scope, inGame, onConnectBoard, opponentId, onCoachLines, onLessons, onBoardPicker, onDismiss)
    }
}

/** Body of "Seu jogo", without the dialog window so tests can lay it out directly. */
@Composable
internal fun ColumnScope.GameMenuContent(
    facade: TrainingFacade,
    scope: kotlinx.coroutines.CoroutineScope,
    inGame: Boolean,
    onConnectBoard: () -> Unit,
    opponentId: String?,
    onCoachLines: () -> Unit,
    onLessons: () -> Unit,
    onBoardPicker: () -> Unit,
    onDismiss: () -> Unit,
    startOnCoachTab: Boolean = false,
) {
    var confirmResign by remember { mutableStateOf(false) }
    val profile by facade.profile.collectAsState()
    val link by facade.link.collectAsState()
    var section by remember { mutableStateOf(if (startOnCoachTab) 1 else 0) }
    run {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            gameMenuTabs().forEachIndexed { index, label ->
                SettingButton(stringResource(label), section == index, { section = index }, Modifier.weight(1f))
            }
        }
        if (section == 0) {
            Text(stringResource(Res.string.match_menu_new_game), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChessButton(stringResource(Res.string.match_new_white), ButtonKind.Primary, { onDismiss(); scope.launch { facade.startGame(PlayerColor.WHITE, opponentId) } }, Modifier.weight(1f).flatShadow(ChessTier.colors.support, 3.dp), SHEET_BUTTON_PADDING)
                ChessButton(stringResource(Res.string.match_new_black), ButtonKind.Primary, { onDismiss(); scope.launch { facade.startGame(PlayerColor.BLACK, opponentId) } }, Modifier.weight(1f).flatShadow(ChessTier.colors.support, 3.dp), SHEET_BUTTON_PADDING)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuAction(Res.string.match_menu_hint, inGame, Modifier.weight(1f)) { onDismiss(); scope.launch { facade.requestHint() } }
                MenuAction(Res.string.match_menu_takeback, inGame, Modifier.weight(1f)) { onDismiss(); scope.launch { facade.takeBack() } }
            }
            MenuAction(if (confirmResign) Res.string.match_menu_resign_confirm else Res.string.match_menu_resign, inGame, Modifier.fillMaxWidth()) {
                if (confirmResign) { onDismiss(); scope.launch { facade.resign() } } else confirmResign = true
            }
            GameAdjustments(facade) { onDismiss(); onBoardPicker() }
            Text(
                if (facade.simulatorOnly) stringResource(Res.string.match_menu_board_screen)
                else listOfNotNull(link.deviceName ?: stringResource(Res.string.match_menu_default_device), link.message).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.support),
            )
            if (!facade.simulatorOnly) {
                if (link.phase == BoardPhase.Connected) {
                    ChessButton(stringResource(Res.string.match_menu_disconnect), ButtonKind.Secondary, { scope.launch { facade.disconnectBoard() } }, Modifier.fillMaxWidth())
                } else {
                    ChessButton(stringResource(Res.string.match_menu_connect), ButtonKind.Secondary, { onDismiss(); onConnectBoard() }, Modifier.fillMaxWidth())
                    Text(stringResource(Res.string.match_menu_connect_note), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (section == 1) {
            VoiceAndCoachSettings(facade, scope)
            ChessButton(stringResource(Res.string.match_menu_coach_lines, LocalCoach.current.trainerOf), ButtonKind.Secondary, { onDismiss(); onCoachLines() }, Modifier.fillMaxWidth())
        }
        ChessButton(stringResource(Res.string.match_menu_lessons), ButtonKind.Secondary, { onDismiss(); onLessons() }, Modifier.fillMaxWidth())
        ChessButton(stringResource(Res.string.match_menu_close), ButtonKind.Secondary, onDismiss, Modifier.fillMaxWidth())
    }
}

/** Secondary menu action; dimmed and inert when [enabled] is false. */
@Composable
private fun MenuAction(label: StringResource, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    ChessButton(stringResource(label), ButtonKind.Secondary, { if (enabled) onClick() }, modifier.alpha(if (enabled) 1f else 0.45f), SHEET_BUTTON_PADDING)
}

/** Tabs of the game menu. Board style is not listed: it has no effect until free training uses it (#126). */
internal fun gameMenuTabs(): List<StringResource> = listOf(Res.string.match_menu_tab_game, Res.string.match_menu_tab_coach)

/** Display label of a teach mode; the shared enum keeps only ids. */
internal fun teachModeLabel(mode: TeachMode): StringResource = when (mode) {
    TeachMode.ALWAYS -> Res.string.match_teach_always
    TeachMode.BLUNDERS -> Res.string.match_teach_blunders
    TeachMode.NEVER -> Res.string.match_teach_never
}

/** Display label of a coach comment frequency (#241). */
internal fun coachFrequencyLabel(frequency: CoachFrequency): StringResource = when (frequency) {
    CoachFrequency.AUTO -> Res.string.settings_coach_comments_auto
    CoachFrequency.FEW -> Res.string.settings_coach_comments_low
    CoachFrequency.NORMAL -> Res.string.settings_coach_comments_normal
    CoachFrequency.MANY -> Res.string.settings_coach_comments_high
}

internal fun coachFrequencyDescription(frequency: CoachFrequency): StringResource = when (frequency) {
    CoachFrequency.AUTO -> Res.string.settings_coach_comments_auto_desc
    CoachFrequency.FEW -> Res.string.settings_coach_comments_low_desc
    CoachFrequency.NORMAL -> Res.string.settings_coach_comments_normal_desc
    CoachFrequency.MANY -> Res.string.settings_coach_comments_high_desc
}

private const val NOTATION_FOCUS_MS = 3500L

/**
 * The resident across the board (#368): name, role and challenge line before the game, their win/lose line after it.
 * Generic placeholder portrait until the tutor's pack brings v1/<tutor>/npcs/<slot>.png.
 */
@Composable
internal fun ResidentBadge(resident: app.chesstier.lessons.Resident, playerScore: Double?, finished: Boolean) {
    val profile = resident.profile
    val line = if (finished) resident.closingKey(playerScore) else profile.challengeKey
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).background(ChessTier.colors.support.copy(alpha = 0.18f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) { Text("♟", style = MaterialTheme.typography.titleMedium.copy(color = ChessTier.colors.support)) }
        Column {
            Text(residentText(profile.nameKey), style = MaterialTheme.typography.titleSmall)
            Text(residentText(profile.roleKey), style = MaterialTheme.typography.labelSmall)
            Text(residentText(line), style = MaterialTheme.typography.labelMedium.copy(color = ChessTier.colors.support))
        }
    }
}

@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
private fun residentText(key: String): String = Res.allStringResources[key]?.let { stringResource(it) } ?: key

/** Silent detail of a key moment (#578): win chance before/after, engine line and punish line. Never spoken. */
@Composable
internal fun ReviewDetailCard(detail: app.chesstier.review.ReviewDetail) {
    val small = MaterialTheme.typography.bodySmall.copy(color = ChessTier.colors.support)
    Column(Modifier.testTag("review-detail"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(Res.string.match_review_win, detail.winBefore.roundToInt(), detail.winAfter.roundToInt()), style = small)
        detail.missedChance?.let { chance ->
            val piece = chance.piece
            val best = chance.bestSan
            val text = when {
                chance.gain == ChanceGain.MATE && best != null -> stringResource(Res.string.match_review_chance_mate, best)
                piece != null && best != null -> stringResource(Res.string.match_review_chance_piece_best, piece, best)
                piece != null -> stringResource(Res.string.match_review_chance_piece, piece)
                chance.gain == ChanceGain.MATERIAL && best != null -> stringResource(Res.string.match_review_chance_material, best)
                best != null -> stringResource(Res.string.match_review_chance_best, best)
                else -> stringResource(Res.string.match_review_chance)
            }
            Text(text, style = small, modifier = Modifier.testTag("review-missed-chance"))
        }
        detail.seizedChance?.let { chance ->
            val piece = chance.piece
            val played = chance.bestSan
            val text = when {
                chance.gain == ChanceGain.MATE && played != null -> stringResource(Res.string.match_review_seized_mate, played)
                piece != null && played != null -> stringResource(Res.string.match_review_seized_piece, piece, played)
                chance.gain == ChanceGain.MATERIAL && played != null -> stringResource(Res.string.match_review_seized_material, played)
                played != null -> stringResource(Res.string.match_review_seized_best, played)
                else -> stringResource(Res.string.match_review_seized)
            }
            Text(text, style = small, modifier = Modifier.testTag("review-seized-chance"))
        }
        if (detail.engineLine.isNotEmpty()) Text(stringResource(Res.string.match_review_engine, detail.engineLine.joinToString(" ")), style = small)
        if (detail.punishLine.isNotEmpty()) Text(stringResource(Res.string.match_review_punish, detail.punishLine.joinToString(" ")), style = small)
    }
}

/** Previous / next / close of the review. In the narrow landscape panel three buttons side by side broke the words ("Anteri/or"), so "Fechar" goes under the other two (#660). */
@Composable
internal fun ReviewButtons(hasPrevious: Boolean, hasNext: Boolean, onPrevious: () -> Unit, onNext: () -> Unit, onClose: () -> Unit) {
    val previous = stringResource(Res.string.match_review_previous)
    val next = stringResource(Res.string.match_review_next)
    val close = stringResource(Res.string.match_review_close)
    if (app.chesstier.ui.LocalBoardLandscape.current) {
        Column(Modifier.fillMaxWidth().testTag("review-buttons"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DsButton(previous, onPrevious, Modifier.weight(1f), enabled = hasPrevious)
                DsButton(next, onNext, Modifier.weight(1f), primary = true, enabled = hasNext)
            }
            DsButton(close, onClose, Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxWidth().testTag("review-buttons"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DsButton(previous, onPrevious, Modifier.weight(1f), enabled = hasPrevious)
            DsButton(next, onNext, Modifier.weight(1f), primary = true, enabled = hasNext)
            DsButton(close, onClose, Modifier.weight(1f))
        }
    }
}

/**
 * The choice after a mistake, under the board (#647). Three buttons share the width, so they use a narrow side padding:
 * at font 1,3 on 360dp "Seguir jogando" broke as "jogand/o" (#715, AC-LAY-01).
 */
@Composable
internal fun TeachingChoiceRow(options: List<Pair<app.chesstier.coach.director.TeachingChoice, String>>, onChoice: (app.chesstier.coach.director.TeachingChoice) -> Unit) {
    Row(Modifier.fillMaxWidth().testTag("teaching-choice"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((choice, label) in options) {
            DsButton(
                label,
                { onChoice(choice) },
                Modifier.weight(1f),
                primary = choice == app.chesstier.coach.director.TeachingChoice.CONTINUE,
                horizontalPadding = 4.dp,
            )
        }
    }
}

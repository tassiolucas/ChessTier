package app.chesstier.game

import app.chesstier.engine.EngineKind
import app.chesstier.engine.MAIA_BINS
import app.chesstier.engine.OPPONENT_ELO_MAX
import app.chesstier.engine.OpponentSpec
import app.chesstier.engine.STOCKFISH_ELO_MAX
import app.chesstier.engine.STOCKFISH_ELO_MIN
import app.chesstier.engine.maiaBinFor
import app.chesstier.engine.opponentFor
import app.chesstier.journey.CommonBoardSet
import app.chesstier.openings.book.BookPlan
import kotlin.math.roundToInt

/** Colour the player asks for in a free match; [RANDOM] is resolved when the match is marked. */
enum class FreeMatchColor { WHITE, BLACK, RANDOM }

/** Everything the player picks before a free match (#269). [clock] null = rising clock, nobody loses on time. */
data class FreeMatchSetup(
    val engine: EngineKind,
    val elo: Int,
    val color: FreeMatchColor,
    val board: CommonBoardSet,
    val clock: TimeControl? = null,
    /** FEN to start from ("Jogar a partir daqui", #303); null = the usual starting position. */
    val startFen: String? = null,
    /** Opening book the bot answers from while it has a move (#522); null = the engine plays from move one. */
    val book: BookPlan? = null,
    /** Debug `moves=` (QA): the whole game as UCI, from [startFen]. The player's moves are played for them and the bot answers from it; empty = a normal match. */
    val script: List<String> = emptyList(),
    /** AC-JOG-13: tutor (Roster id) escolhido como adversário; null = o motor, sem tutor (AC-JOG-12). Com tutor o Elo é fixo e não se reajusta na partida. */
    val tutorId: String? = null,
)

/** Elo range [kind] can be offered at in the free match picker. */
fun freeEloRange(kind: EngineKind): IntRange = when (kind) {
    EngineKind.HUMAN_MAIA -> MAIA_BINS.first()..MAIA_BINS.last()
    EngineKind.STOCKFISH -> 0..OPPONENT_ELO_MAX
}

/**
 * Opponent of a free match: the chosen [kind] at the Elo it can actually play.
 * Maia snaps to its rating bins; Stockfish below 1100 is the weakened beginner, from 1100 up it never plays under 1320 (UCI_Elo floor).
 */
fun freeOpponentSpec(kind: EngineKind, elo: Int): OpponentSpec = when (kind) {
    EngineKind.HUMAN_MAIA -> {
        val bin = maiaBinFor(elo.coerceIn(freeEloRange(kind)))
        OpponentSpec(kind, bin, bin, 8, "Maia $bin.")
    }
    EngineKind.STOCKFISH ->
        if (elo < MAIA_BINS.first()) opponentFor(elo)
        else {
            val target = elo.coerceIn(STOCKFISH_ELO_MIN, STOCKFISH_ELO_MAX)
            OpponentSpec(kind, target, 1900, 20, "Stockfish Elo $target.")
        }
}

/** Elo shown when the picker opens. */
const val FREE_ELO_DEFAULT = 1500

/** The Elo slider moves in steps of this size; the ends of [freeEloRange] are always reachable (#544). */
const val FREE_ELO_STEP = 50

/** Elo the slider lands on for a raw [value]: the nearest multiple of [FREE_ELO_STEP], kept inside what [kind] can play. */
fun snapFreeElo(kind: EngineKind, value: Float): Int =
    ((value / FREE_ELO_STEP).roundToInt() * FREE_ELO_STEP).coerceIn(freeEloRange(kind))

/** Elo shortcuts of the picker; the value is clamped to what the engine can play. */
enum class FreeEloPreset(val elo: Int) { BEGINNER(600), TRAINING(1200), CHALLENGE(1800) }

/** Clock categories of the picker, each with its rhythms (base + increment per move). */
enum class FreeClockCategory(val rhythms: List<TimeControl>) {
    BULLET(listOf(rhythm(1, 0), rhythm(2, 1))),
    BLITZ(listOf(rhythm(3, 0), rhythm(3, 2), rhythm(5, 0))),
    RAPID(listOf(rhythm(10, 0), rhythm(15, 10))),
    CLASSIC(listOf(rhythm(30, 0), rhythm(90, 30))),
}

private fun rhythm(minutes: Int, incrementSeconds: Int) = TimeControl(minutes * 60_000L, incrementSeconds * 1_000L)

/** Elo a shortcut selects for [kind]. */
fun presetFreeElo(kind: EngineKind, preset: FreeEloPreset): Int = preset.elo.coerceIn(freeEloRange(kind))

/** Bot level relative to the player's own Elo (#367): a bit easier, equal, a bit harder. */
enum class FreeLevel(val offset: Int) { EASIER(-100), SAME(0), HARDER(100) }

/** Elo the free-match picker offers for [level]: the player's Elo plus the offset, kept inside what [kind] can play. */
fun levelFreeElo(kind: EngineKind, playerElo: Int, level: FreeLevel): Int = (playerElo + level.offset).coerceIn(freeEloRange(kind))

/** Adversário escolhido antes do Jogo livre (AC-JOG-13): o motor sem tutor, ou um tutor já apresentado nas Lições. */
sealed interface FreeOpponent {
    data object Engine : FreeOpponent
    data class Tutor(val id: String) : FreeOpponent
}

/** Elo fixo de um tutor no Jogo livre: o meio da faixa dele no Roster (Carol 800–1000 = 900). */
fun freeTutorElo(tutorId: String): Int {
    val tutor = requireNotNull(app.chesstier.journey.Roster.byId(tutorId)) { "unknown tutor: $tutorId" }
    return (tutor.eloMin + tutor.eloMax) / 2
}

/**
 * Elo do adversário para a dificuldade [level] (Fácil/Médio/Difícil = [FreeLevel]): contra o motor parte do Elo do jogador,
 * contra um tutor parte do Elo fixo dele; ±100 e sempre dentro do que [kind] toca.
 */
fun freeOpponentElo(opponent: FreeOpponent, kind: EngineKind, playerElo: Int, level: FreeLevel): Int = when (opponent) {
    FreeOpponent.Engine -> if (engineBelowMaiaFloor(kind, playerElo, level)) (playerElo + level.offset).coerceAtLeast(0) else levelFreeElo(kind, playerElo, level)
    is FreeOpponent.Tutor -> levelFreeElo(kind, freeTutorElo(opponent.id), level)
}

/**
 * Motor do adversário "Motor de xadrez" para [level]: o escolhido ([kind]), salvo quando base ± 100 cai abaixo do piso do Maia (1100):
 * aí vale o Stockfish iniciante (o caminho de nível abaixo do piso, como no resto do app), para o Fácil ser de fato mais fácil que o Médio.
 */
fun freeOpponentKind(opponent: FreeOpponent, kind: EngineKind, playerElo: Int, level: FreeLevel): EngineKind = when (opponent) {
    FreeOpponent.Engine -> if (engineBelowMaiaFloor(kind, playerElo, level)) EngineKind.STOCKFISH else kind
    is FreeOpponent.Tutor -> EngineKind.STOCKFISH
}

private fun engineBelowMaiaFloor(kind: EngineKind, playerElo: Int, level: FreeLevel): Boolean =
    kind == EngineKind.HUMAN_MAIA && playerElo + level.offset < MAIA_BINS.first()

/** Tutores que a bottom sheet oferece, na ordem do Roster: só os já apresentados nas Lições ([seen] = cartão/vídeo visto). */
fun presentedTutorIds(seen: Set<String>, lessons: app.chesstier.lessons.LessonsProgress): List<String> =
    app.chesstier.journey.Roster.all.map { it.id }.filter { app.chesstier.lessons.TutorPresentation.presented(it, seen, lessons) }

/** What the "Jogo livre" tab shows (#356, #494): the match itself, or the setup of a new one. No intermediate screen. */
enum class FreePlayEntry {
    Setup, Match;

    companion object {
        /** The match shows while a game runs or the tab holds one (just started, or finished and still on display). */
        fun of(gameActive: Boolean, matchOpen: Boolean): FreePlayEntry = if (gameActive || matchOpen) Match else Setup
    }
}

/** What the free-play tab does to the game clock when it appears or disappears (#494). */
enum class FreePlayClock {
    Pause, Resume, Keep;

    companion object {
        /** Leaving the tab pauses a running game; coming back resumes it straight away (the choice recorded in #494). */
        fun on(wasShown: Boolean, shown: Boolean, gameActive: Boolean): FreePlayClock = when {
            !gameActive || wasShown == shown -> Keep
            shown -> Resume
            else -> Pause
        }
    }
}

/** Whether the tab holds a match on display; [leave] drops a finished one so the next visit opens the setup. */
data class FreePlayTab(val matchOpen: Boolean = false, val forceSetup: Boolean = false) {
    /** AC-JOG-17: "Iniciar Jogo Livre" da Início abre a preparação de uma partida nova, mesmo com uma salva ou em curso. */
    fun openNew(): FreePlayTab = copy(forceSetup = true)

    /** AC-JOG-17: "Continuar partida" na preparação volta à partida salva ou em curso. */
    fun resume(): FreePlayTab = FreePlayTab(matchOpen = true)

    /** What the tab shows now; [forceSetup] beats a running or saved game until the player picks one of the two. */
    fun entry(gameActive: Boolean): FreePlayEntry = if (forceSetup) FreePlayEntry.Setup else FreePlayEntry.of(gameActive, matchOpen)

    fun start(): FreePlayTab = FreePlayTab(matchOpen = true)

    /** A game in progress stays; a finished or never-started one is released. The "new game" request ends with the visit. */
    fun leave(gameActive: Boolean): FreePlayTab = if (gameActive) copy(forceSetup = false) else FreePlayTab()

    /** A saved unfinished game opens the tab on the match (cold start), unless the player asked for a new one. */
    fun withSavedGame(saved: Boolean): FreePlayTab = if (saved && !forceSetup) copy(matchOpen = true) else this
}

/** Colours offered in the free-match setup: the player picks one, no draw (#356). */
val FREE_COLOR_CHOICES: List<FreeMatchColor> = listOf(FreeMatchColor.WHITE, FreeMatchColor.BLACK)

/** Colour selected when the setup opens. */
val FREE_COLOR_DEFAULT: FreeMatchColor = FreeMatchColor.WHITE

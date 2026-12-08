package app.chesstier.qa

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.GameRecord
import app.chesstier.data.KeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.engine.EngineKind
import app.chesstier.game.AnimationSpeedPreference
import app.chesstier.game.AnimationSpeed
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.freeTutorElo
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.LESSONS_TO_OPEN_CHALLENGE
import app.chesstier.journey.Roster
import app.chesstier.knowledge.KnowledgeProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.KnowledgeTree
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.review.KeyMoment
import app.chesstier.review.MissedChance

/**
 * QA seed (#maestro): the state a script wants to start from, parsed from the debug launch parameters.
 * Inert data: only the debug build's launch code (`androidDebug`) builds and applies it; see `DebugLaunchReleaseGuardTest`.
 * A field left null is left alone. Invalid values make [parse] return null, so a typo never seeds half a state.
 */
data class DebugSeed(
    val name: String? = null,
    val coachId: String? = null,
    val elo: Int? = null,
    /** Games played; `> 0` also hides the "Primeira partida" dialog that covers the first match. */
    val gamesPlayed: Int? = null,
    /** "Primeiros passos" done; implied by [completed] > 0. */
    val firstSteps: Boolean? = null,
    /** Stops of Sarah's trail done (0..15). */
    val completed: Int? = null,
    val animation: AnimationSpeed? = null,
    /** Saves a short lost game with one key moment, so "revisão da última partida" has something to open. */
    val lastGame: Boolean = false,
    /** AC-REV-12 (#831): saves a won game with no key moment, so "Revisar partidas" answers "Partida limpa, nada a revisar". */
    val cleanGame: Boolean = false,
    /** AC-REV-12 (#831): saves the quick win 1.e4 f6 2.d4 g5 3.Qh5#, whose review is the chances the player seized. */
    val quickWin: Boolean = false,
    /**
     * Tower floor the player is on (1..12): floors below it are won, so the tutor and the Elo band are that floor's.
     * The Elo shown is clamped to the band of the current floor, so when [elo] is set and this is not, the floor is the one
     * whose band holds [elo] (`elo=1500` is "TIER 6 · ELO 1500", not 400 on Sarah's floor).
     */
    val floor: Int? = null,
    /** Ids da árvore de conhecimento semeados como dominados (AC-DEV-03); a semente não semeia pré-requisitos por conta própria. */
    val mastered: List<String>? = null,
    /**
     * Tutores já apresentados (AC-VOZ-16, `markIntroVideoSeen`), ex. `presented=sarah`. `completed`/`firstSteps` não bastam: a regra do
     * produto (`TutorPresentation.presented`) exige o vídeo visto, `completed > 0` ou posição resolvida, e `firstSteps` sozinho não é nenhum deles.
     */
    val presented: List<String>? = null,
    /** AC-DEV-05: with [floor], that floor's challenge card is open (4 lessons done) instead of the floor just unlocked. */
    val challengeOpen: Boolean = false,
) {
    val isEmpty: Boolean get() = this == DebugSeed()

    /** Writes the seed through the same repositories the app reads, before the facade is built. */
    suspend fun apply(store: KeyValueStore) {
        val repo = LocalProgressRepository(store)
        var profile = repo.getProfile()
        name?.let { profile = profile.copy(name = it) }
        coachId?.let { profile = profile.copy(coachId = it) }
        val atFloor = floor ?: elo?.let(::floorForElo)
        elo?.let { profile = profile.copy(estimatedRating = it) }
        gamesPlayed?.let { profile = profile.copy(gamesPlayed = it) }
        repo.saveProfile(profile)
        atFloor?.let { repo.saveJourney(journeyAt(it, challengeOpen)) }
        if (completed != null || firstSteps != null) {
            val done = completed ?: 0
            repo.saveLessonProgress(
                TutorLessons.SARAH.tutorId,
                LessonProgress(completed = done, firstSteps = firstSteps ?: (done > 0)),
            )
        }
        mastered?.let { ids ->
            val book = repo.getKnowledge()
            val seeded = ids.associateWith { id ->
                val games = KnowledgeTree.byId(id)!!.masteryRule.gamesToMaster
                KnowledgeProgress(id, KnowledgeState.MASTERED, uses = games, gamesUsed = games)
            }
            repo.saveKnowledge(book.copy(progress = book.progress + seeded))
        }
        presented?.forEach { repo.markIntroVideoSeen(it) }
        animation?.let { AnimationSpeedPreference(store).select(it) }
        if (lastGame) repo.addGame(SAMPLE_GAME, countsForRating = false)
        if (cleanGame) repo.addGame(CLEAN_GAME, countsForRating = false)
        if (quickWin) repo.addGame(QUICK_WIN_GAME, countsForRating = false)
    }

    companion object {
        /** Parses `name`, `coach`, `elo`, `games`, `floor`, `firstSteps`, `completed`, `anim`, `lastGame`, `mastered`, `presented`; null if one is invalid. */
        fun parse(params: Map<String, String>): DebugSeed? {
            val elo = optional(params, "elo") { it.toIntOrNull()?.takeIf { v -> v in 0..3000 } } ?: return null
            val games = optional(params, "games") { it.toIntOrNull()?.takeIf { v -> v in 0..100_000 } } ?: return null
            val completed = optional(params, "completed") { it.toIntOrNull()?.takeIf { v -> v in 0..TutorLessons.STOPS } } ?: return null
            val firstSteps = optional(params, "firstSteps", ::flag) ?: return null
            val lastGame = optional(params, "lastGame", ::flag) ?: return null
            val cleanGame = optional(params, "cleanGame", ::flag) ?: return null
            val quickWin = optional(params, "quickWin", ::flag) ?: return null
            val floor = optional(params, "floor") { it.toIntOrNull()?.takeIf { v -> v in 1..Roster.FLOORS } } ?: return null
            // An Elo outside the band of the asked floor would be clamped on screen: a seed that lies is rejected instead.
            floor.value?.let { f -> elo.value?.let { e -> if (e !in Roster.forFloor(f)!!.let { o -> o.eloMin..o.eloMax }) return null } }
            val mastered = optional(params, "mastered") { raw ->
                raw.split(',').map { it.trim() }.takeIf { ids -> ids.all { id -> KnowledgeTree.byId(id) != null } }
            } ?: return null
            val coach = optional(params, "coach") { it.takeIf(COACH_ID::matches) } ?: return null
            val presented = optional(params, "presented") { raw -> raw.split(',').takeIf { ids -> ids.all(COACH_ID::matches) } } ?: return null
            val anim = optional(params, "anim") { id -> AnimationSpeed.entries.firstOrNull { it.id == id } } ?: return null
            return DebugSeed(
                name = params["name"], coachId = coach.value, elo = elo.value, gamesPlayed = games.value,
                firstSteps = firstSteps.value, completed = completed.value, animation = anim.value,
                lastGame = lastGame.value ?: false, cleanGame = cleanGame.value ?: false, quickWin = quickWin.value ?: false, floor = floor.value, mastered = mastered.value, presented = presented.value,
            )
        }

        /** The floor whose Elo band holds [elo] (the last one for the top of the range). */
        fun floorForElo(elo: Int): Int = Roster.all.firstOrNull { elo < it.eloMax }?.floor ?: Roster.FLOORS

        /** Journey standing on [floor]: every floor below it won, [floor] open, the rest locked. */
        fun journeyAt(floor: Int, challengeOpen: Boolean = false): JourneyProgress = JourneyProgress(
            List(Roster.FLOORS) { i ->
                when {
                    i + 1 < floor -> FloorProgress.Won
                    i + 1 == floor -> if (challengeOpen) FloorProgress.ChallengeOpen(LESSONS_TO_OPEN_CHALLENGE) else FloorProgress.Unlocked
                    else -> FloorProgress.Locked
                }
            },
        )

        /** The seed of `challenge?floor=N` (AC-DEV-05): floor N standing with its challenge open; null when `floor` is missing or invalid. */
        fun forChallenge(params: Map<String, String>): DebugSeed? {
            val floor = params["floor"]?.toIntOrNull()?.takeIf { it in 1..Roster.FLOORS } ?: return null
            return DebugSeed(floor = floor, challengeOpen = true)
        }

        private class Opt<T>(val value: T?)

        /** Absent key = [Opt] of null; present and valid = its value; present and invalid = null (the seed is rejected). */
        private fun <T> optional(params: Map<String, String>, key: String, convert: (String) -> T?): Opt<T>? {
            val raw = params[key] ?: return Opt(null)
            return convert(raw)?.let { Opt(it) }
        }

        private fun flag(v: String): Boolean? = when (v.lowercase()) { "1", "true" -> true; "0", "false" -> false; else -> null }

        /** Parameters that make up a seed; any of them in a launch means "seed before starting". */
        val KEYS = setOf("name", "coach", "elo", "games", "firstSteps", "completed", "anim", "lastGame", "cleanGame", "quickWin", "floor", "mastered", "presented")

        private val COACH_ID = Regex("[a-z0-9-]+")

        private val AFTER_F3_E5 = "rnbqkbnr/pppp1ppp/8/4p3/8/5P2/PPPPP1PP/RNBQKBNR w KQkq - 0 2"

        /** A won game where nothing happened worth reviewing: no key moment. */
        val CLEAN_GAME = GameRecord(
            id = "debug-seed-clean", playedAt = "2026-01-02T12:00:00Z", result = "1-0", pgn = "1. e4 e5 2. Nf3 Nc6", userColor = "white",
            engineElo = 1500, summary = "Partida limpa semeada para QA.", keyMoments = emptyList(),
        )

        /** 1.e4 f6 2.d4 g5 3.Qh5#: the player never errs, the opponent does twice; the key moments are the chances seized. */
        val QUICK_WIN_GAME = GameRecord(
            id = "debug-seed-quick-win", playedAt = "2026-01-03T12:00:00Z", result = "1-0", pgn = "1. e4 f6 2. d4 g5 3. Qh5#", userColor = "white",
            engineElo = 1500, summary = "Vitória rápida semeada para QA.",
            keyMoments = listOf(
                KeyMoment(
                    ply = 3, san = "d4", uci = "d2d4", byPlayer = true, fenBefore = "rnbqkbnr/ppppp1pp/5p2/8/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2",
                    quality = "GOOD", playerWinBefore = 75.0, playerWinAfter = 76.0, seizedChance = MissedChance("f6", "f7f6"),
                ),
                KeyMoment(
                    ply = 5, san = "Qh5#", uci = "d1h5", byPlayer = true, fenBefore = "rnbqkbnr/ppppp2p/5p2/6p1/3PP3/8/PPP2PPP/RNBQKBNR w KQkq - 0 3",
                    bestUci = "d1h5", bestSan = "Qh5#", bestMate = 1, quality = "BEST", playerWinBefore = 95.0, playerWinAfter = 100.0,
                    seizedChance = MissedChance("g5", "g7g5"),
                ),
            ),
        )

        /** Fool's mate: 1.f3 e5 2.g4 Qh4#, lost by the player (white) on the second move. */
        val SAMPLE_GAME = GameRecord(
            id = "debug-seed-game",
            playedAt = "2026-01-01T12:00:00Z",
            result = "0-1",
            pgn = "1. f3 e5 2. g4 Qh4#",
            userColor = "white",
            engineElo = 1500,
            summary = "Partida de exemplo semeada para QA.",
            keyMoments = listOf(
                KeyMoment(
                    ply = 3, san = "g4", uci = "g2g4", byPlayer = true, fenBefore = AFTER_F3_E5,
                    bestUci = "e2e4", bestSan = "e4", quality = "BLUNDER", playerWinBefore = 50.0, playerWinAfter = 0.0,
                ),
            ),
        )
    }
}

/**
 * The free match a `free-match` launch sets up: [params] `oelo` (opponent Elo, falls back to `elo`), `color`, `engine`, `board`, `fen`, `moves` (scripted game);
 * `tutor` (Roster id, AC-JOG-13: o adversário já escolhido na sheet "Contra quem você joga?", com o Elo fixo dele, salvo `oelo`; motor Stockfish, como a sheet);
 * null if one is invalid. `elo` is also the seed's Elo, which picks the tower floor and so the character on scene: to play a
 * 800 Elo opponent with Sarah on scene use `floor=1&oelo=800` (`floor=1&elo=800` is a seed that lies, refused).
 */
fun debugFreeMatch(params: Map<String, String>): FreeMatchSetup? {
    val tutorId = params["tutor"]?.also { if (Roster.byId(it) == null) return null }
    val elo = (params["oelo"] ?: params["elo"])?.let { it.toIntOrNull()?.takeIf { v -> v in 0..3000 } ?: return null } ?: tutorId?.let(::freeTutorElo) ?: 1200
    val color = params["color"]?.let { c -> FreeMatchColor.entries.firstOrNull { it.name.equals(c, true) } ?: return null } ?: FreeMatchColor.WHITE
    val engine = params["engine"]?.let { e -> EngineKind.entries.firstOrNull { it.name.equals(e, true) } ?: return null } ?: if (tutorId != null) EngineKind.STOCKFISH else EngineKind.HUMAN_MAIA
    val board = params["board"]?.let { b -> CommonBoardSet.entries.firstOrNull { it.id == b } ?: return null } ?: CommonBoardSet.CLASSICO
    val fen = params["fen"]?.also { f -> if (runCatching { ChessGame.fromFen(f) }.isFailure) return null }
    val script = params["moves"]?.let { parseDebugMoves(it, fen) ?: return null }.orEmpty()
    return FreeMatchSetup(engine = engine, elo = elo, color = color, board = board, startFen = fen, script = script, tutorId = tutorId)
}

/**
 * The `moves=` list of a `free-match` launch (`d4,d5,Bf4`; SAN or UCI, separated by commas or spaces) as UCI, replayed from [startFen]
 * (null = the initial position). null when empty or when any move is illegal, so a typo refuses the launch instead of playing half a line.
 */
fun parseDebugMoves(raw: String, startFen: String?): List<String>? {
    val tokens = raw.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return null
    val game = runCatching { ChessGame.fromFen(startFen ?: ChessGame.STARTING_FEN) }.getOrNull() ?: return null
    return tokens.map { token ->
        val move = Move.fromUci(token)?.takeIf { game.isLegal(it) } ?: game.parseMove(token) ?: return null
        if (!game.applyMove(move)) return null
        move.uci()
    }
}

/** What a `free-match?fala=<x>` launch makes the coach do once the match is up (debug, QA of the long bubble and the teaching panel). */
enum class DebugFreeSpeech(val param: String) {
    /** The longest real Sarah line of the match catalog (`OPINIAO.queen_early_poor.1`, 108 chars, with voice clip). */
    LONG("longa"),

    /** Opens the teaching moment (question, explanation and the "Seguir jogando" / "Tentar de novo" / "Voltar meu lance" buttons). */
    TEACHING("ensino"),

    /** AC-VOZ-13: a fala de rotina da Sarah e, logo atrás, a narração `PARTIDA.mova` do adversário (lance injetado, sem motor): têm de sair nessa ordem, sem corte. */
    SEQUENCE("sequencia"),

    /** AC-VOZ-13: a fala de rotina longa e, no meio dela, o alerta de erro grave: o alerta corta a fala (`por: erro grave`). */
    SEVERE_MISTAKE("erro-grave"),
    ;

    companion object {
        /** Catalog id of the line [LONG] speaks. */
        const val LONG_LINE_ID = "OPINIAO.queen_early_poor.1"

        /** Catalog id of the severe-mistake line [SEVERE_MISTAKE] speaks (`ERRO.captura.1`). */
        const val SEVERE_LINE_ID = "ERRO.captura.1"

        /** How long after the routine line is on the air the [SEVERE_MISTAKE] alert arrives. */
        const val ALERT_AFTER_MS = 1_500L

        /** Null = no `fala`; an unknown value is [Invalid] so the launch is refused instead of silently ignored. */
        fun parse(params: Map<String, String>): Result<DebugFreeSpeech?> {
            val raw = params["fala"] ?: return Result.success(null)
            return entries.firstOrNull { it.param == raw }?.let { Result.success(it) }
                ?: Result.failure(IllegalArgumentException("fala inválida: $raw"))
        }
    }
}

/**
 * Debug `lessons/trail?scroll=top|bottom` (QA, #782): the list of the 15 lessons opens already at that end, so a script in landscape and font 1.3x
 * needs no swipe to reach the header ("ANDAR 1 · ELO 0–400") or the "Primeiros passos" card (the list normally opens scrolled to the next lesson).
 */
enum class DebugListScroll(val param: String) {
    TOP("top"),
    BOTTOM("bottom"),
    ;

    companion object {
        /** Null = no `scroll`; an unknown value fails so the launch is refused instead of silently ignored. */
        fun parse(params: Map<String, String>): Result<DebugListScroll?> {
            val raw = params["scroll"] ?: return Result.success(null)
            return entries.firstOrNull { it.param == raw }?.let { Result.success(it) }
                ?: Result.failure(IllegalArgumentException("scroll inválido: $raw"))
        }
    }
}

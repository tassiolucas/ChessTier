package app.chesstier.qa

import app.chesstier.chess.ChessGame
import app.chesstier.data.GameRecord
import app.chesstier.data.KeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.engine.EngineKind
import app.chesstier.game.AnimationSpeedPreference
import app.chesstier.game.AnimationSpeed
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.journey.CommonBoardSet
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.review.KeyMoment

/**
 * QA seed (#maestro): the state a script wants to start from, parsed from the debug launch parameters.
 * Inert data: only the debug build's launch code (`androidDebug`) builds and applies it; see `DebugLaunchReleaseGuardTest`.
 * A field left null is left alone. Invalid values make [parse] return null, so a typo never seeds half a state.
 */
data class DebugSeed(
    val name: String? = null,
    val coachId: String? = null,
    val elo: Int? = null,
    val gamesPlayed: Int? = null,
    /** "Primeiros passos" done; implied by [completed] > 0. */
    val firstSteps: Boolean? = null,
    /** Stops of Sarah's trail done (0..15). */
    val completed: Int? = null,
    val animation: AnimationSpeed? = null,
    /** Saves a short lost game with one key moment, so "revisão da última partida" has something to open. */
    val lastGame: Boolean = false,
) {
    val isEmpty: Boolean get() = this == DebugSeed()

    /** Writes the seed through the same repositories the app reads, before the facade is built. */
    suspend fun apply(store: KeyValueStore) {
        val repo = LocalProgressRepository(store)
        var profile = repo.getProfile()
        name?.let { profile = profile.copy(name = it) }
        coachId?.let { profile = profile.copy(coachId = it) }
        elo?.let { profile = profile.copy(estimatedRating = it) }
        gamesPlayed?.let { profile = profile.copy(gamesPlayed = it) }
        repo.saveProfile(profile)
        if (completed != null || firstSteps != null) {
            val done = completed ?: 0
            repo.saveLessonProgress(
                TutorLessons.SARAH.tutorId,
                LessonProgress(completed = done, firstSteps = firstSteps ?: (done > 0)),
            )
        }
        animation?.let { AnimationSpeedPreference(store).select(it) }
        if (lastGame) repo.addGame(SAMPLE_GAME, countsForRating = false)
    }

    companion object {
        /** Parses `name`, `coach`, `elo`, `games`, `firstSteps`, `completed`, `anim`, `lastGame`; null if one is invalid. */
        fun parse(params: Map<String, String>): DebugSeed? {
            val elo = optional(params, "elo") { it.toIntOrNull()?.takeIf { v -> v in 0..3000 } } ?: return null
            val games = optional(params, "games") { it.toIntOrNull()?.takeIf { v -> v in 0..100_000 } } ?: return null
            val completed = optional(params, "completed") { it.toIntOrNull()?.takeIf { v -> v in 0..TutorLessons.STOPS } } ?: return null
            val firstSteps = optional(params, "firstSteps", ::flag) ?: return null
            val lastGame = optional(params, "lastGame", ::flag) ?: return null
            val coach = optional(params, "coach") { it.takeIf(COACH_ID::matches) } ?: return null
            val anim = optional(params, "anim") { id -> AnimationSpeed.entries.firstOrNull { it.id == id } } ?: return null
            return DebugSeed(
                name = params["name"], coachId = coach.value, elo = elo.value, gamesPlayed = games.value,
                firstSteps = firstSteps.value, completed = completed.value, animation = anim.value,
                lastGame = lastGame.value ?: false,
            )
        }

        private class Opt<T>(val value: T?)

        /** Absent key = [Opt] of null; present and valid = its value; present and invalid = null (the seed is rejected). */
        private fun <T> optional(params: Map<String, String>, key: String, convert: (String) -> T?): Opt<T>? {
            val raw = params[key] ?: return Opt(null)
            return convert(raw)?.let { Opt(it) }
        }

        private fun flag(v: String): Boolean? = when (v.lowercase()) { "1", "true" -> true; "0", "false" -> false; else -> null }

        /** Parameters that make up a seed; any of them in a launch means "seed before starting". */
        val KEYS = setOf("name", "coach", "elo", "games", "firstSteps", "completed", "anim", "lastGame")

        private val COACH_ID = Regex("[a-z0-9-]+")

        private val AFTER_F3_E5 = "rnbqkbnr/pppp1ppp/8/4p3/8/5P2/PPPPP1PP/RNBQKBNR w KQkq - 0 2"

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

/** The free match a `free-match` launch sets up: [params] `elo`, `color`, `engine`, `board`, `fen`; null if one is invalid. */
fun debugFreeMatch(params: Map<String, String>): FreeMatchSetup? {
    val elo = params["elo"]?.let { it.toIntOrNull()?.takeIf { v -> v in 0..3000 } ?: return null } ?: 1200
    val color = params["color"]?.let { c -> FreeMatchColor.entries.firstOrNull { it.name.equals(c, true) } ?: return null } ?: FreeMatchColor.WHITE
    val engine = params["engine"]?.let { e -> EngineKind.entries.firstOrNull { it.name.equals(e, true) } ?: return null } ?: EngineKind.HUMAN_MAIA
    val board = params["board"]?.let { b -> CommonBoardSet.entries.firstOrNull { it.id == b } ?: return null } ?: CommonBoardSet.CLASSICO
    val fen = params["fen"]?.also { f -> if (runCatching { ChessGame.fromFen(f) }.isFailure) return null }
    return FreeMatchSetup(engine = engine, elo = elo, color = color, board = board, startFen = fen)
}

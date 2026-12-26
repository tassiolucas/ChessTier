package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame
import app.chesstier.data.GameRecord
import app.chesstier.history.MatchHistory
import app.chesstier.history.MatchKind
import app.chesstier.history.MatchOutcome
import app.chesstier.match.PgnMoves
import app.chesstier.openings.book.LineKind
import app.chesstier.openings.book.OpeningBookTree
import app.chesstier.openings.book.Recognition
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlinx.serialization.Serializable

/** The first move of a game that the book does not know: [ply] is 1-based, [byPlayer] false when the opponent made it. */
data class BookExit(val ply: Int, val byPlayer: Boolean, val san: String) {
    /** Full-move number of [ply] (ply 7 is move 4). */
    val moveNumber: Int get() = (ply + 1) / 2
}

/**
 * One saved game read against the opening book (#467).
 * [studied] is the trail of ficha lines (main, variants, traps) the game went through, shallowest first; empty when the book
 * only knows a catalog name or nothing. [recognized] is the last thing the book called the game, null when it never knew it:
 * no name is ever made up.
 */
data class OpeningGame(
    val color: PackSide,
    val outcome: MatchOutcome,
    val recognized: Recognition?,
    val studied: List<Recognition>,
    val exit: BookExit?,
    /** When the game was played (ms); null when the save has no readable date. */
    val playedAtMs: Long? = null,
    /** The ficha whose family the book's catalog names this game as (London, Ruy Lopez), when the game never reached the end of one of its lines. */
    val family: String? = null,
)

/** What to train next, with only numbers the history proves. Counts are over the last [window] games. */
@Serializable
data class OpeningSuggestion(
    val packId: String,
    val lineId: String,
    val title: String,
    /** The variant's name; null when the main line is the suggestion. */
    val lineName: String?,
    val color: PackSide,
    /** Games of the whole opening (every line of the pack) in the window. */
    val playedInOpening: Int,
    val window: Int,
    /** Of the suggested line: lost games, games the player left the book in, and the move of the latest such exit. */
    val lost: Int,
    val leftBook: Int,
    val lastLeftMove: Int?,
) {
    /** The one reason shown for this line: leaving the book (the move of the latest exit) beats losing; null when it has neither. */
    val reason: SuggestionReason?
        get() = lastLeftMove?.let { SuggestionReason.LeftBook(it) } ?: lost.takeIf { it > 0 }?.let { SuggestionReason.Losses(it) }
}

/** Why a line is suggested, in what the history proves about that line alone. */
sealed interface SuggestionReason {
    data class LeftBook(val move: Int) : SuggestionReason
    data class Losses(val count: Int) : SuggestionReason
}

/**
 * Reads the player's local game history as openings and picks the line to train next. Pure and deterministic: the same games,
 * book and packs give the same answer. Recency: the newest game weighs [WINDOW], the one before it one less, and so on.
 */
object OpeningHistory {
    /** Games read, newest first. */
    const val WINDOW = 20
    /** Fewer games than this say nothing about a tendency. */
    const val MIN_GAMES = 3
    /** An opening played fewer times than this is not yet a habit. */
    const val MIN_IN_OPENING = 2
    /** Moves replayed per game: the book ends long before. */
    private const val MAX_PLY = 30

    /** [records] newest first, as the repository keeps them. Lessons, unfinished games and games from a custom start are left out. */
    fun read(records: List<GameRecord>, tree: OpeningBookTree): List<OpeningGame> =
        records.asSequence()
            .filter { it.startFen == null && MatchKind.of(it) != MatchKind.LESSON }
            .mapNotNull(MatchHistory::entryOf)
            .take(WINDOW)
            .map { entry ->
                val color = if (entry.playedWhite) PackSide.WHITE else PackSide.BLACK
                walk(PgnMoves.sans(entry.record.pgn), color, entry.outcome, tree).copy(playedAtMs = entry.playedAtMs)
            }
            .toList()

    private fun walk(sans: List<String>, color: PackSide, outcome: MatchOutcome, tree: OpeningBookTree): OpeningGame {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        var recognized: Recognition? = null
        val studied = mutableListOf<Recognition>()
        var exit: BookExit? = null
        val names = mutableListOf<String>()
        for ((i, san) in sans.take(MAX_PLY).withIndex()) {
            val move = game.parseMove(san)
            if (move == null || !game.applyMove(move)) break
            val here = tree.recognize(game)
            if (here == null) {
                // Only a game that was in the book can leave it (a first move the book lacks is just unknown).
                if (recognized != null) {
                    val ply = i + 1
                    exit = BookExit(ply, byPlayer = (ply % 2 == 1) == (color == PackSide.WHITE), san = san)
                    break
                }
                continue
            }
            recognized = here
            if (names.lastOrNull() != here.name) names += here.name
            if (here.kind != LineKind.CATALOG && here.studyId != null && studied.lastOrNull() != here) studied += here
        }
        // The deepest catalog name that belongs to a ficha's family; the names before it are the more general.
        val family = names.asReversed().firstNotNullOfOrNull { tree.families.match(it) }
        return OpeningGame(color, outcome, recognized, studied, exit, family = family)
    }

    /** The packs the [games] went through; the caller loads them for [suggest]. */
    fun packIds(games: List<OpeningGame>): Set<String> = games.flatMap { g -> g.studied.mapNotNull { it.studyId } + listOfNotNull(g.family) }.toSet()

    /** The line of [pack] a book recognition stands for: the main line, or the variant/trap with the same name. */
    private fun lineOf(pack: TrainingPack, r: Recognition): String? =
        if (r.kind == LineKind.MAIN) pack.lines.firstOrNull()?.id
        else pack.lines.firstOrNull { squash("${pack.title}: ${it.name}") == squash(r.name) }?.id

    private fun squash(text: String) = text.split(' ').filter { it.isNotEmpty() }.joinToString(" ")

    /** Where [game] belongs among the trainable lines: the deepest line of its trail that [pack] trains, from the player's side. */
    private fun placeOf(game: OpeningGame, packs: Map<String, TrainingPack>): Place? {
        for (r in game.studied.asReversed()) {
            val pack = packs[r.studyId] ?: continue
            if (pack.phase != PackPhase.OPENING || pack.side != game.color) continue
            val line = lineOf(pack, r) ?: continue
            return Place(pack, line)
        }
        // Not on a line of a ficha, but the catalog names the game as the family of one the player plays from this side: its main line.
        game.family?.let { id -> packs[id] }?.takeIf { it.phase == PackPhase.OPENING && it.side == game.color }?.let { return Place(it, it.lines.first().id) }
        return null
    }

    private class Place(val pack: TrainingPack, val lineId: String)

    private class Tally(val pack: TrainingPack, val lineId: String, val color: PackSide) {
        var weight = 0
        var trouble = 0
        var games = 0
        var lost = 0
        var leftBook = 0
        var lastLeftMove: Int? = null
        var newest = Int.MAX_VALUE
        var lastPlayedAtMs: Long? = null
    }

    private class Tallies(val lines: List<Tally>, val inOpening: Map<String, Int>)

    /** Lines of openings played from the pack's side at least [MIN_IN_OPENING] times, most "trouble" first (see [suggest]). */
    private fun tally(games: List<OpeningGame>, packs: Map<String, TrainingPack>): Tallies? {
        if (games.size < MIN_GAMES) return null
        val tallies = LinkedHashMap<Triple<String, String, PackSide>, Tally>()
        val inOpening = HashMap<String, Int>()
        games.forEachIndexed { i, game ->
            val place = placeOf(game, packs) ?: return@forEachIndexed
            inOpening[place.pack.id] = (inOpening[place.pack.id] ?: 0) + 1
            val t = tallies.getOrPut(Triple(place.pack.id, place.lineId, game.color)) { Tally(place.pack, place.lineId, game.color) }
            val w = WINDOW - i
            val lost = game.outcome == MatchOutcome.LOSS
            val left = game.exit?.byPlayer == true
            t.weight += w
            t.trouble += w * ((if (lost) 1 else 0) + (if (left) 1 else 0))
            t.games++
            if (lost) t.lost++
            if (left) { t.leftBook++; if (t.lastLeftMove == null) t.lastLeftMove = game.exit?.moveNumber }
            t.newest = minOf(t.newest, i)
            game.playedAtMs?.let { at -> t.lastPlayedAtMs = maxOf(t.lastPlayedAtMs ?: at, at) }
        }
        val lines = tallies.values.filter { (inOpening[it.pack.id] ?: 0) >= MIN_IN_OPENING }
            .sortedWith(compareByDescending<Tally> { it.trouble }.thenByDescending { it.weight }.thenBy { it.newest }.thenBy { it.pack.id }.thenBy { it.lineId })
        return Tallies(lines, inOpening)
    }

    /** One opening the player plays: the [lineId] to train in it is the one with most trouble ([suggest]'s rule), [games] counts the whole opening. */
    data class PlayedOpening(val pack: TrainingPack, val lineId: String, val games: Int, val window: Int, val lastPlayedAtMs: Long?)

    /** Every opening the player plays often enough to be a habit, one entry each, the most troubled first. Empty with too little history. */
    fun played(games: List<OpeningGame>, packs: Map<String, TrainingPack>): List<PlayedOpening> {
        val t = tally(games, packs) ?: return emptyList()
        return t.lines.groupBy { it.pack.id }.map { (packId, lines) ->
            PlayedOpening(lines.first().pack, lines.first().lineId, t.inOpening.getValue(packId), games.size, lines.mapNotNull { it.lastPlayedAtMs }.maxOrNull())
        }
    }

    /**
     * The line to train next, or null while the history is too short to say (the Academy then stays as it is).
     * Among the lines of openings played at least [MIN_IN_OPENING] times from the player's side, the winner is the one with most
     * weighted trouble (games lost, games the player left the book in), then the most played, then the most recent.
     */
    fun suggest(games: List<OpeningGame>, packs: Map<String, TrainingPack>): OpeningSuggestion? = suggestions(games, packs).firstOrNull()

    /** One candidate per opening the player plays, best first ([suggest] is the first), so a screen that already shows one can take the next. */
    fun suggestions(games: List<OpeningGame>, packs: Map<String, TrainingPack>): List<OpeningSuggestion> {
        val t = tally(games, packs) ?: return emptyList()
        return t.lines.distinctBy { it.pack.id }.map { best ->
            val main = best.pack.lines.first().id == best.lineId
            OpeningSuggestion(
                packId = best.pack.id, lineId = best.lineId, title = best.pack.title,
                lineName = if (main) null else best.pack.lines.first { it.id == best.lineId }.name,
                color = best.color, playedInOpening = t.inOpening.getValue(best.pack.id), window = games.size,
                lost = best.lost, leftBook = best.leftBook, lastLeftMove = best.lastLeftMove,
            )
        }
    }
}

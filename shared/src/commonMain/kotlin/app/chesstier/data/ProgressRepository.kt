package app.chesstier.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.math.pow
import kotlin.math.roundToInt

interface ProgressRepository {
    suspend fun getProfile(): PlayerProfile
    suspend fun saveProfile(profile: PlayerProfile)
    /** Stores the game; [countsForRating] false (training proof) keeps profile, rating and win/loss counts untouched. */
    suspend fun addGame(record: GameRecord, countsForRating: Boolean = true)
    suspend fun recentGames(limit: Int = 10): List<GameRecord>
    suspend fun addCoachNote(kind: String, content: String)
    suspend fun recentNotes(limit: Int = 10): List<Pair<String, String>>

    /** Quantas vezes o jogador executou cada conceito (id do conceito -> usos); base dos selos (#10) e da #11. */
    suspend fun conceptUses(): Map<String, Int> = emptyMap()

    /** Conta mais um uso do conceito e devolve o total depois de contar (1 = primeira vez). */
    suspend fun recordConceptUse(conceptId: String): Int = 1

    /** Quebra-cabeças que nasceram das partidas (#65), do mais antigo ao mais novo. */
    suspend fun gamePuzzles(): List<app.chesstier.puzzle.GamePuzzle> = emptyList()

    /** Guarda o quebra-cabeça da partida; false se a mesma posição e solução já estavam guardadas (achar depois de perder atualiza). */
    suspend fun recordGamePuzzle(puzzle: app.chesstier.puzzle.GamePuzzle): Boolean = true

    /** Agenda de revisão, rating de treino e puzzles resolvidos (#66); dado salvo antigo não tem e volta vazio. */
    suspend fun getPuzzleTraining(): app.chesstier.puzzle.PuzzleTraining = app.chesstier.puzzle.PuzzleTraining()
    suspend fun savePuzzleTraining(training: app.chesstier.puzzle.PuzzleTraining) {}

    /** Progresso da trilha do bairro (#233); dado salvo antigo não tem e volta no início. */
    /** Best stars per lesson (AC-AUL-45), saved next to the lesson progress. */
    suspend fun getStars(): app.chesstier.stars.StarBook = app.chesstier.stars.StarBook()
    suspend fun saveStars(book: app.chesstier.stars.StarBook) {}

    suspend fun getLessonProgress(tutorId: String): app.chesstier.lessons.LessonProgress = app.chesstier.lessons.LessonProgress()
    suspend fun saveLessonProgress(tutorId: String, progress: app.chesstier.lessons.LessonProgress) {}

    /** Whether the player already watched [tutorId]'s presentation video (#283). */
    suspend fun introVideoSeen(tutorId: String): Boolean = false
    suspend fun markIntroVideoSeen(tutorId: String) {}

    /** #438: whether this tutor already did the one-time "Prazer em te conhecer". */
    suspend fun tutorGreeted(tutorId: String): Boolean = false
    suspend fun markTutorGreeted(tutorId: String) {}

    /** #438: the last start-of-game line this tutor said, so the next game does not repeat it (even after a restart). */
    suspend fun lastOpeningLine(tutorId: String): String? = null
    suspend fun saveLastOpeningLine(tutorId: String, line: String) {}

    /** Estatísticas por conceito/abertura entre partidas (#12). */
    suspend fun getStats(): app.chesstier.memory.PlayerStats = app.chesstier.memory.PlayerStats()
    suspend fun saveStats(stats: app.chesstier.memory.PlayerStats) {}

    /** Estado de cada conhecimento da árvore (#11). */
    suspend fun getKnowledge(): app.chesstier.knowledge.KnowledgeBook = app.chesstier.knowledge.KnowledgeBook()
    suspend fun saveKnowledge(book: app.chesstier.knowledge.KnowledgeBook) {}

    /** Progresso por andar da jornada dos 12 adversários (#116). */
    suspend fun getJourney(): app.chesstier.journey.JourneyProgress = app.chesstier.journey.JourneyProgress()
    suspend fun saveJourney(journey: app.chesstier.journey.JourneyProgress) {}

    /** Posições concluídas por lição do treino do andar (#122). */
    suspend fun getLessonPositions(): app.chesstier.training.LessonPositions = app.chesstier.training.LessonPositions()
    suspend fun saveLessonPositions(positions: app.chesstier.training.LessonPositions) {}

    /**
     * Saves journey and lesson positions as one step. The journey goes first: a crash in between leaves the lesson
     * completed with stale positions (harmless, positions only matter for the lesson in progress), never positions
     * ahead of a journey that did not register the completion.
     */
    suspend fun saveTrainingProgress(progress: app.chesstier.training.TrainingProgress) {
        saveJourney(progress.journey)
        saveLessonPositions(progress.positions)
    }
}

@Serializable
data class CoachNote(val kind: String, val content: String, val createdAt: String = "")

/** Repositório que grava perfil, partidas e notas em um [KeyValueStore] como JSON. */
class LocalProgressRepository(
    private val store: KeyValueStore,
    private val maxGames: Int = 500,
    private val maxNotes: Int = 200,
) : ProgressRepository {
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private var profile: PlayerProfile = loadProfile() ?: PlayerProfile()
    private val games: MutableList<GameRecord> =
        (load(KEY_GAMES, ListSerializer(GameRecord.serializer())) ?: emptyList()).toMutableList()
    private val notes: MutableList<CoachNote> =
        (load(KEY_NOTES, ListSerializer(CoachNote.serializer())) ?: emptyList()).toMutableList()
    private val uses: MutableMap<String, Int> =
        (load(KEY_CONCEPTS, MapSerializer(String.serializer(), Int.serializer())) ?: emptyMap()).toMutableMap()

    override suspend fun getProfile(): PlayerProfile = mutex.withLock { profile }

    override suspend fun saveProfile(profile: PlayerProfile) = mutex.withLock {
        this.profile = profile
        store.putString(KEY_PROFILE, json.encodeToString(PlayerProfile.serializer(), profile))
    }

    override suspend fun addGame(record: GameRecord, countsForRating: Boolean) = mutex.withLock {
        games.add(0, record)
        while (games.size > maxGames) games.removeAt(games.lastIndex)
        if (countsForRating) profile = updateProfileAfterGame(profile, record)
        store.putString(KEY_GAMES, json.encodeToString(ListSerializer(GameRecord.serializer()), games))
        store.putString(KEY_PROFILE, json.encodeToString(PlayerProfile.serializer(), profile))
    }

    override suspend fun recentGames(limit: Int): List<GameRecord> = mutex.withLock { games.take(limit) }

    override suspend fun addCoachNote(kind: String, content: String) = mutex.withLock {
        notes.add(0, CoachNote(kind, content, app.chesstier.platform.isoTimestamp()))
        while (notes.size > maxNotes) notes.removeAt(notes.lastIndex)
        store.putString(KEY_NOTES, json.encodeToString(ListSerializer(CoachNote.serializer()), notes))
    }

    override suspend fun recentNotes(limit: Int): List<Pair<String, String>> =
        mutex.withLock { notes.take(limit).map { it.kind to it.content } }

    override suspend fun conceptUses(): Map<String, Int> = mutex.withLock { uses.toMap() }

    override suspend fun recordConceptUse(conceptId: String): Int = mutex.withLock {
        val total = (uses[conceptId] ?: 0) + 1
        uses[conceptId] = total
        store.putString(KEY_CONCEPTS, json.encodeToString(MapSerializer(String.serializer(), Int.serializer()), uses))
        total
    }

    private val puzzles: MutableList<app.chesstier.puzzle.GamePuzzle> =
        (load(KEY_PUZZLES, ListSerializer(app.chesstier.puzzle.GamePuzzle.serializer())) ?: emptyList()).toMutableList()

    override suspend fun gamePuzzles(): List<app.chesstier.puzzle.GamePuzzle> = mutex.withLock { puzzles.toList() }

    override suspend fun recordGamePuzzle(puzzle: app.chesstier.puzzle.GamePuzzle): Boolean = mutex.withLock {
        fun sameSpot(p: app.chesstier.puzzle.GamePuzzle) =
            p.solutionUci == puzzle.solutionUci && p.fen.split(' ').take(4) == puzzle.fen.split(' ').take(4)
        val at = puzzles.indexOfFirst(::sameSpot)
        val changed = at < 0 || (puzzle.found && !puzzles[at].found)
        if (at < 0) puzzles.add(puzzle) else if (changed) puzzles[at] = puzzle
        if (changed) store.putString(KEY_PUZZLES, json.encodeToString(ListSerializer(app.chesstier.puzzle.GamePuzzle.serializer()), puzzles))
        changed
    }

    private var puzzleTraining: app.chesstier.puzzle.PuzzleTraining =
        load(KEY_PUZZLE_TRAINING, app.chesstier.puzzle.PuzzleTraining.serializer()) ?: app.chesstier.puzzle.PuzzleTraining()

    override suspend fun getPuzzleTraining(): app.chesstier.puzzle.PuzzleTraining = mutex.withLock { puzzleTraining }

    override suspend fun savePuzzleTraining(training: app.chesstier.puzzle.PuzzleTraining) = mutex.withLock {
        puzzleTraining = training
        store.putString(KEY_PUZZLE_TRAINING, json.encodeToString(app.chesstier.puzzle.PuzzleTraining.serializer(), training))
    }

    /** "tutor-lessons.v1" wins ("lessons.v1" belongs to LessonPositions); a save with only the old "trail.v1" is migrated to Sarah's lessons; anything else starts fresh. */
    private var lessons: app.chesstier.lessons.LessonsProgress =
        app.chesstier.lessons.LessonsProgress.restore(store.getString(KEY_LESSONS_PROGRESS), store.getString(KEY_TRAIL))

    override suspend fun getLessonProgress(tutorId: String): app.chesstier.lessons.LessonProgress = mutex.withLock { lessons.of(tutorId) }

    override suspend fun saveLessonProgress(tutorId: String, progress: app.chesstier.lessons.LessonProgress) = mutex.withLock {
        lessons = lessons.with(tutorId, progress)
        store.putString(KEY_LESSONS_PROGRESS, app.chesstier.lessons.LessonsProgress.encode(lessons))
    }

    private var stars: app.chesstier.stars.StarBook = app.chesstier.stars.StarBook.restore(store.getString(KEY_STARS))

    override suspend fun getStars(): app.chesstier.stars.StarBook = mutex.withLock { stars }

    override suspend fun saveStars(book: app.chesstier.stars.StarBook) = mutex.withLock {
        stars = book
        store.putString(KEY_STARS, app.chesstier.stars.StarBook.encode(book))
    }

    private var seenVideos: Set<String> = app.chesstier.lessons.SeenIntroVideos.restore(store.getString(KEY_INTRO_VIDEOS))

    override suspend fun introVideoSeen(tutorId: String): Boolean = mutex.withLock { tutorId in seenVideos }

    override suspend fun markIntroVideoSeen(tutorId: String) = mutex.withLock {
        seenVideos = seenVideos + tutorId
        store.putString(KEY_INTRO_VIDEOS, app.chesstier.lessons.SeenIntroVideos.encode(seenVideos))
    }

    private var greeted: Set<String> = app.chesstier.lessons.SeenIntroVideos.restore(store.getString(KEY_GREETED))

    override suspend fun tutorGreeted(tutorId: String): Boolean = mutex.withLock { tutorId in greeted }

    override suspend fun markTutorGreeted(tutorId: String) = mutex.withLock {
        greeted = greeted + tutorId
        store.putString(KEY_GREETED, app.chesstier.lessons.SeenIntroVideos.encode(greeted))
    }

    private val lastOpenings: MutableMap<String, String> =
        (load(KEY_LAST_OPENING, MapSerializer(String.serializer(), String.serializer())) ?: emptyMap()).toMutableMap()

    override suspend fun lastOpeningLine(tutorId: String): String? = mutex.withLock { lastOpenings[tutorId] }

    override suspend fun saveLastOpeningLine(tutorId: String, line: String) = mutex.withLock {
        lastOpenings[tutorId] = line
        store.putString(KEY_LAST_OPENING, json.encodeToString(MapSerializer(String.serializer(), String.serializer()), lastOpenings))
    }

    private var stats: app.chesstier.memory.PlayerStats =
        (load(KEY_STATS, app.chesstier.memory.PlayerStats.serializer()) ?: app.chesstier.memory.PlayerStats())
            .let(app.chesstier.memory.OpeningRenames::migrate) // #789: perfis salvos com o nome antigo do Sistema London passam ao nome novo

    override suspend fun getStats(): app.chesstier.memory.PlayerStats = mutex.withLock { stats }

    private var knowledge: app.chesstier.knowledge.KnowledgeBook =
        load(KEY_KNOWLEDGE, app.chesstier.knowledge.KnowledgeBook.serializer()) ?: app.chesstier.knowledge.KnowledgeBook()

    override suspend fun getKnowledge(): app.chesstier.knowledge.KnowledgeBook = mutex.withLock { knowledge }

    override suspend fun saveKnowledge(book: app.chesstier.knowledge.KnowledgeBook) = mutex.withLock {
        knowledge = book
        store.putString(KEY_KNOWLEDGE, json.encodeToString(app.chesstier.knowledge.KnowledgeBook.serializer(), book))
    }

    /** Perfil salvo antigo (ou corrompido/inválido) não tem jornada: começa no andar 1, sem tocar no Elo estimado. */
    private var journey: app.chesstier.journey.JourneyProgress =
        load(KEY_JOURNEY, app.chesstier.journey.JourneyProgress.serializer()) ?: app.chesstier.journey.JourneyProgress()

    override suspend fun getJourney(): app.chesstier.journey.JourneyProgress = mutex.withLock { journey }

    override suspend fun saveJourney(journey: app.chesstier.journey.JourneyProgress) = mutex.withLock {
        this.journey = journey
        store.putString(KEY_JOURNEY, json.encodeToString(app.chesstier.journey.JourneyProgress.serializer(), journey))
    }

    private var lessonPositions: app.chesstier.training.LessonPositions =
        load(KEY_LESSONS, app.chesstier.training.LessonPositions.serializer()) ?: app.chesstier.training.LessonPositions()

    override suspend fun getLessonPositions(): app.chesstier.training.LessonPositions = mutex.withLock { lessonPositions }

    override suspend fun saveLessonPositions(positions: app.chesstier.training.LessonPositions) = mutex.withLock {
        lessonPositions = positions
        store.putString(KEY_LESSONS, json.encodeToString(app.chesstier.training.LessonPositions.serializer(), positions))
    }

    override suspend fun saveTrainingProgress(progress: app.chesstier.training.TrainingProgress) = mutex.withLock {
        store.putString(KEY_JOURNEY, json.encodeToString(app.chesstier.journey.JourneyProgress.serializer(), progress.journey))
        journey = progress.journey
        store.putString(KEY_LESSONS, json.encodeToString(app.chesstier.training.LessonPositions.serializer(), progress.positions))
        lessonPositions = progress.positions
    }

    override suspend fun saveStats(stats: app.chesstier.memory.PlayerStats) = mutex.withLock {
        this.stats = stats
        store.putString(KEY_STATS, json.encodeToString(app.chesstier.memory.PlayerStats.serializer(), stats))
    }

    /** Perfil salvo sem `coachId` é de quem nunca escolheu coach: migra para a Sarah (#643). Os cancelados (Lia e Phael, 25/12/2026) migram para a Sarah; quem escolheu outro tutor fica como está. */
    private fun loadProfile(): PlayerProfile? = store.getString(KEY_PROFILE)?.let { raw ->
        runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val withCoach = if ("coachId" in obj) obj else JsonObject(obj + ("coachId" to JsonPrimitive(LEGACY_COACH_ID)))
            // AC-TUT-15: a cancelled coach is also rewritten in the file now; only that field changes, so nothing else of the save is touched.
            if ((obj["coachId"] as? JsonPrimitive)?.content in REMOVED_COACH_IDS) {
                runCatching { store.putString(KEY_PROFILE, json.encodeToString(JsonObject.serializer(), JsonObject(obj + ("coachId" to JsonPrimitive(NEW_PROFILE_COACH_ID))))) }
            }
            json.decodeFromJsonElement(PlayerProfile.serializer(), withCoach).let { it.copy(coachId = canonicalCoachId(it.coachId)) }
        }.getOrNull()
    }

    private fun <T> load(key: String, serializer: kotlinx.serialization.KSerializer<T>): T? =
        store.getString(key)?.let { raw -> runCatching { json.decodeFromString(serializer, raw) }.getOrNull() }

    private companion object {
        const val KEY_PROFILE = "profile.v1"
        const val KEY_GAMES = "games.v1"
        const val KEY_NOTES = "notes.v1"
        const val KEY_CONCEPTS = "concepts.v1"
        const val KEY_PUZZLES = "game-puzzles.v1"
        const val KEY_PUZZLE_TRAINING = "puzzle-training.v1"
        const val KEY_STATS = "stats.v1"
        const val KEY_KNOWLEDGE = "knowledge.v1"
        const val KEY_JOURNEY = "journey.v1"
        const val KEY_LESSONS = "lessons.v1"
        const val KEY_TRAIL = "trail.v1"
        const val KEY_LESSONS_PROGRESS = "tutor-lessons.v1"
        const val KEY_STARS = "lesson-stars.v1"
        const val KEY_INTRO_VIDEOS = "intro-videos.v1"
        const val KEY_LAST_OPENING = "last-opening.v1"
        const val KEY_GREETED = "greeted-tutors.v1"
    }
}

class InMemoryProgressRepository : ProgressRepository by LocalProgressRepository(InMemoryKeyValueStore())

/** Pontuação do jogador (1, 0,5 ou 0) a partir do resultado PGN. */
fun playerScore(result: String, userColor: String): Double? = when (result) {
    "1-0" -> if (userColor == "white") 1.0 else 0.0
    "0-1" -> if (userColor == "white") 0.0 else 1.0
    "1/2-1/2" -> 0.5
    else -> null
}

/** Atualização Elo clássica: K=40 nas 30 primeiras partidas, depois 20. */
fun updateProfileAfterGame(profile: PlayerProfile, record: GameRecord): PlayerProfile {
    val score = playerScore(record.result, record.userColor) ?: return profile
    val expected = 1.0 / (1.0 + 10.0.pow((record.engineElo - profile.estimatedRating) / 400.0))
    val k = if (profile.gamesPlayed < 30) 40 else 20
    val delta = (k * (score - expected)).roundToInt()
    return profile.copy(
        estimatedRating = (profile.estimatedRating + delta).coerceIn(100, 3200),
        gamesPlayed = profile.gamesPlayed + 1,
        wins = profile.wins + if (score == 1.0) 1 else 0,
        losses = profile.losses + if (score == 0.0) 1 else 0,
        draws = profile.draws + if (score == 0.5) 1 else 0,
    )
}

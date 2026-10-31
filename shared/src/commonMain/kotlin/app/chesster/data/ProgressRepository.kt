package app.chesster.data

interface ProgressRepository {
    suspend fun getProfile(): PlayerProfile
    suspend fun saveProfile(profile: PlayerProfile)
    suspend fun addGame(record: GameRecord)
    suspend fun recentGames(limit: Int = 10): List<GameRecord>
    suspend fun addCoachNote(kind: String, content: String)
    suspend fun recentNotes(limit: Int = 10): List<Pair<String, String>>
}

class InMemoryProgressRepository : ProgressRepository {
    private var profile = PlayerProfile()
    private val games = mutableListOf<GameRecord>()
    private val notes = mutableListOf<Pair<String, String>>()

    override suspend fun getProfile(): PlayerProfile = profile

    override suspend fun saveProfile(profile: PlayerProfile) {
        this.profile = profile
    }

    override suspend fun addGame(record: GameRecord) {
        games.add(0, record)
        profile = updateProfileAfterGame(profile, record)
    }

    override suspend fun recentGames(limit: Int): List<GameRecord> = games.take(limit)

    override suspend fun addCoachNote(kind: String, content: String) {
        notes.add(0, kind to content)
    }

    override suspend fun recentNotes(limit: Int): List<Pair<String, String>> = notes.take(limit)

    companion object {
        fun updateProfileAfterGame(profile: PlayerProfile, record: GameRecord): PlayerProfile {
            var w = profile.wins
            var l = profile.losses
            var d = profile.draws
            when (record.result) {
                "1-0" -> if (record.userColor == "white") w++ else l++
                "0-1" -> if (record.userColor == "white") l++ else w++
                else -> d++
            }
            val score = when (record.result) {
                "1-0" -> if (record.userColor == "white") 1.0 else 0.0
                "0-1" -> if (record.userColor == "white") 0.0 else 1.0
                else -> 0.5
            }
            val delta = ((score - 0.5) * 32).toInt()
            val newRating = (profile.estimatedRating + delta).coerceIn(800, 2600)
            var engine = profile.engineElo
            if (newRating > engine + 80) engine = (engine + 50).coerceAtMost(newRating)
            if (newRating < engine - 120) engine = (engine - 50).coerceAtLeast(1100)
            return profile.copy(
                estimatedRating = newRating,
                engineElo = engine,
                gamesPlayed = profile.gamesPlayed + 1,
                wins = w,
                losses = l,
                draws = d,
            )
        }
    }
}

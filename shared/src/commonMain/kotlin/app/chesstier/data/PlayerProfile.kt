package app.chesstier.data

import kotlinx.serialization.Serializable

@Serializable
data class PlayerProfile(
    val name: String = "Jogador",
    val estimatedRating: Int = 1200,
    val engineElo: Int = 1500,
    val engineKind: String = "HUMAN_MAIA",
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val recurringMistakes: List<String> = emptyList(),
    /** Estilo visual do tabuleiro/peças (id de ChessStyles no app). */
    val boardStyle: String = "jornal",
    /** Personagem que treina o jogador (id de CoachCharacters no app). */
    val coachId: String = "lia",
    /** true = coach sem voz (botão de mudo no menu). */
    val voiceMuted: Boolean = false,
    /** Momento de ensino após erro: "always", "blunders" ou "never" (TeachMode). */
    val teachMode: String = "always",
)

@Serializable
data class GameRecord(
    val id: String = "",
    val playedAt: String = "",
    val result: String = "",
    val pgn: String = "",
    val userColor: String = "white",
    val engineElo: Int = 1500,
    val analysisJson: String = "{}",
    /** Resumo do coach no fim da partida (#17). */
    val summary: String = "",
    /** Lances-chave para rever a partida (#17). */
    val keyMoments: List<app.chesstier.review.KeyMoment> = emptyList(),
)

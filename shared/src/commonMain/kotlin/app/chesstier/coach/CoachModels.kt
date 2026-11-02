package app.chesstier.coach

import kotlinx.serialization.Serializable

enum class CoachPhase { OPENING, MIDDLEGAME, ENDGAME, POST_GAME }

@Serializable
data class CoachMessage(
    val phase: String,
    val text: String,
    val suggestedPlan: String? = null,
)

@Serializable
data class CoachRequest(
    val fen: String,
    val moveList: List<String>,
    val userColor: String,
    val phase: String,
    val profileSummary: String,
)

interface CoachProvider {
    suspend fun openingTip(request: CoachRequest): CoachMessage
    suspend fun middlegameTip(request: CoachRequest): CoachMessage
    suspend fun endgameTip(request: CoachRequest): CoachMessage
    suspend fun liveCommentary(request: CoachRequest): CoachMessage
    suspend fun postGameReview(pgn: String, analysisJson: String, profileJson: String): String
}

class MockCoachProvider : CoachProvider {
    override suspend fun openingTip(request: CoachRequest) = CoachMessage(
        CoachPhase.OPENING.name,
        "Controle o centro e desenvolva cavaleiros e bispos antes de subir a dama.",
        "Objetivo: completar o desenvolvimento até o lance 10.",
    )

    override suspend fun middlegameTip(request: CoachRequest) = CoachMessage(
        CoachPhase.MIDDLEGAME.name,
        "Procure alvos no rei dele e peões fracos. Calcule trocas antes de executar.",
    )

    override suspend fun endgameTip(request: CoachRequest) = CoachMessage(
        CoachPhase.ENDGAME.name,
        "Ative o rei, suba peões passados e evite afogamentos.",
    )

    override suspend fun liveCommentary(request: CoachRequest) = CoachMessage(
        request.phase,
        "Posição atual: ${request.fen}. Continue pressionando onde o motor humano (Maia) tende a errar menos.",
    )

    override suspend fun postGameReview(pgn: String, analysisJson: String, profileJson: String): String =
        "Revisão simulada.\n\nConfigure Firebase Functions + chave LLM para análise completa.\n\nPGN recebido com ${pgn.length} caracteres."
}

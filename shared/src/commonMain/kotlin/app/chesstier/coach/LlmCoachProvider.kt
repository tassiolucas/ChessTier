package app.chesstier.coach

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable

@Serializable
private data class ChatMessage(val role: String, val content: String)

@Serializable
private data class ChatRequest(val model: String, val messages: List<ChatMessage>, val temperature: Double = 0.35)

@Serializable
private data class ChatChoice(val message: ChatMessage)

@Serializable
private data class ChatResponse(val choices: List<ChatChoice>)

/**
 * Cliente HTTP genérico (OpenAI-compatible).
 * Em produção, prefira chamar uma **Firebase Callable Function** para esconder a API key.
 */
class LlmCoachProvider(
    private val http: HttpClient,
    private val apiKey: String,
    private val baseUrl: String = "https://api.openai.com/v1",
    private val model: String = "gpt-4o-mini",
) : CoachProvider {
    private val systemPrompt =
        "Você é o treinador de xadrez do ChessTier. Responda em português do Brasil, " +
            "com notação algébrica. Explique planos práticos para abertura, meio-jogo e final."

    override suspend fun openingTip(request: CoachRequest): CoachMessage =
        phaseMessage(CoachPhase.OPENING, request)

    override suspend fun middlegameTip(request: CoachRequest): CoachMessage =
        phaseMessage(CoachPhase.MIDDLEGAME, request)

    override suspend fun endgameTip(request: CoachRequest): CoachMessage =
        phaseMessage(CoachPhase.ENDGAME, request)

    override suspend fun liveCommentary(request: CoachRequest): CoachMessage =
        phaseMessage(CoachPhase.valueOf(request.phase), request)

    override suspend fun postGameReview(pgn: String, analysisJson: String, profileJson: String): String {
        val user = """
            Revisão pós-partida.
            PGN:
            $pgn
            Análise engine:
            $analysisJson
            Perfil:
            $profileJson
        """.trimIndent()
        return complete(systemPrompt, user)
    }

    private suspend fun phaseMessage(phase: CoachPhase, request: CoachRequest): CoachMessage {
        val user = """
            Fase: ${phase.name}
            FEN: ${request.fen}
            Lances: ${request.moveList.joinToString(" ")}
            Cor do jogador: ${request.userColor}
            Perfil: ${request.profileSummary}
            Dê 2-3 frases objetivas sobre o que fazer agora.
        """.trimIndent()
        val text = complete(systemPrompt, user)
        return CoachMessage(phase.name, text)
    }

    private suspend fun complete(system: String, user: String): String {
        val response: ChatResponse = http.post("$baseUrl/chat/completions") {
            contentType(ContentType.Application.Json)
            header("Authorization", "Bearer $apiKey")
            setBody(
                ChatRequest(
                    model = model,
                    messages = listOf(
                        ChatMessage("system", system),
                        ChatMessage("user", user),
                    ),
                ),
            )
        }.body()
        return response.choices.first().message.content
    }
}

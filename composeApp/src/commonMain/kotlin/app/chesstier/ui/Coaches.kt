package app.chesstier.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import app.chesstier.coach.CoachVoice
import app.chesstier.resources.Res
import app.chesstier.resources.coach_lia
import app.chesstier.resources.coach_phael
import app.chesstier.resources.coach_sara
import app.chesstier.speech.VoiceSpec
import org.jetbrains.compose.resources.DrawableResource

/**
 * Personagem que treina o jogador: retrato, nome e jeito de falar.
 *
 * Para criar uma personagem nova:
 * 1. coloque a ilustração em `composeResources/drawable/coach_<id>.jpg`
 *    (retrato vertical 4:5, ~512×640, rosto no terço de cima);
 * 2. crie um [CoachCharacter] abaixo;
 * 3. registre em [CoachCharacters.all].
 *
 * O id é o que fica salvo no perfil do jogador (`PlayerProfile.coachId`).
 */
data class CoachCharacter(
    val id: String,
    val name: String,
    /** Retrato (uma imagem só, mostrada no espaço da foto durante a partida). */
    val portrait: DrawableResource,
    /** Onde ancorar o corte quando o espaço do retrato tem outra proporção. */
    val portraitFocus: Alignment = Alignment.TopCenter,
    /** Gênero gramatical para os textos ("a Lia", "o Bruno"). */
    val feminine: Boolean = true,
    /** Uma linha de apresentação, para a escolha de personagem. */
    val tagline: String = "",
    /** Traços de personalidade lidos pelo diretor e pelo redator de falas (em `shared`). */
    val voice: CoachVoice = CoachVoice(),
) {
    /** "a Lia" / "o Bruno". */
    val withArticle: String get() = (if (feminine) "a " else "o ") + name

    /** "da treinadora" / "do treinador", for titles. */
    val trainerOf: String get() = if (feminine) "da treinadora" else "do treinador"

    /** "A Lia" / "O Bruno". */
    val withArticleCap: String get() = withArticle.replaceFirstChar { it.uppercase() }
}

/**
 * Velocidade e tom da fala a partir da personalidade: mais calor = mais calma e tom um pouco mais agudo;
 * mais exigência = fala um pouco mais ligeira; mais humor = tom mais vivo.
 */
fun CoachVoice.toVoiceSpec(): VoiceSpec = VoiceSpec(
    rate = (1.05f - 0.15f * warmth + 0.1f * strictness).coerceIn(0.8f, 1.2f),
    pitch = (0.95f + 0.1f * warmth + 0.05f * humor).coerceIn(0.8f, 1.2f),
)

object CoachCharacters {
    val Lia = CoachCharacter(
        id = "lia",
        name = "Lia",
        portrait = Res.drawable.coach_lia,
        tagline = "Calma, direta e bem-humorada. Explica o porquê de cada lance.",
        voice = app.chesstier.coach.CoachPersonas.Lia.voice,
    )

    val Phael = CoachCharacter(
        id = "phael",
        name = "Phael",
        portrait = Res.drawable.coach_phael,
        feminine = false,
        tagline = "Seu amigo da faculdade, viciado em xadrez como você. Joga bem e explica sem pesar.",
        voice = app.chesstier.coach.CoachPersonas.Phael.voice,
    )

    /** A Sarah é a primeira tutora (#548) e o padrão do perfil novo (#627); ainda não é escolhível, então fica fora de [all]. */
    val Sarah = CoachCharacter(
        id = "sarah",
        name = "Sarah",
        portrait = Res.drawable.coach_sara,
        tagline = "A primeira tutora da Rua dos Gatos. Paciente e direta.",
        voice = app.chesstier.coach.CoachPersonas.Sarah.voice,
    )

    val all: List<CoachCharacter> = listOf(Phael, Lia)

    fun byId(id: String?): CoachCharacter = (all + Sarah).firstOrNull { it.id == id } ?: Lia
}

/** Personagem atual (fornecida pelo App a partir do perfil do jogador). */
val LocalCoach = staticCompositionLocalOf { CoachCharacters.Lia }

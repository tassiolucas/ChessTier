package app.chesstier.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import app.chesstier.resources.Res
import app.chesstier.resources.coach_lia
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
    /**
     * Traços de personalidade para o motor de falas (calor, humor, exigência...).
     * Por enquanto descritivos; a evolução das falas vai ler daqui.
     */
    val voice: CoachVoice = CoachVoice(),
) {
    /** "a Lia" / "o Bruno". */
    val withArticle: String get() = (if (feminine) "a " else "o ") + name

    /** "A Lia" / "O Bruno". */
    val withArticleCap: String get() = withArticle.replaceFirstChar { it.uppercase() }
}

data class CoachVoice(
    /** 0 = seca e técnica, 1 = muito acolhedora. */
    val warmth: Float = 0.7f,
    /** 0 = sem piadas, 1 = brinca o tempo todo. */
    val humor: Float = 0.4f,
    /** 0 = deixa passar, 1 = aponta cada imprecisão. */
    val strictness: Float = 0.5f,
)

object CoachCharacters {
    val Lia = CoachCharacter(
        id = "lia",
        name = "Lia",
        portrait = Res.drawable.coach_lia,
        tagline = "Calma, direta e bem-humorada. Explica o porquê de cada lance.",
        voice = CoachVoice(warmth = 0.75f, humor = 0.45f, strictness = 0.5f),
    )

    val all: List<CoachCharacter> = listOf(Lia)

    fun byId(id: String?): CoachCharacter = all.firstOrNull { it.id == id } ?: Lia
}

/** Personagem atual (fornecida pelo App a partir do perfil do jogador). */
val LocalCoach = staticCompositionLocalOf { CoachCharacters.Lia }

package app.chesstier.academy.middlegame

import app.chesstier.resources.Res
import app.chesstier.resources.academy_middlegame_calc_candidates_explanation
import app.chesstier.resources.academy_middlegame_calc_candidates_intro
import app.chesstier.resources.academy_middlegame_calc_candidates_option1
import app.chesstier.resources.academy_middlegame_calc_candidates_option2
import app.chesstier.resources.academy_middlegame_calc_candidates_option3
import app.chesstier.resources.academy_middlegame_calc_candidates_title
import app.chesstier.resources.academy_middlegame_calc_staged_explanation
import app.chesstier.resources.academy_middlegame_calc_staged_intro
import app.chesstier.resources.academy_middlegame_calc_staged_option1
import app.chesstier.resources.academy_middlegame_calc_staged_option2
import app.chesstier.resources.academy_middlegame_calc_staged_option3
import app.chesstier.resources.academy_middlegame_calc_staged_title
import app.chesstier.resources.academy_middlegame_fund_open_file_explanation
import app.chesstier.resources.academy_middlegame_fund_open_file_intro
import app.chesstier.resources.academy_middlegame_fund_open_file_option1
import app.chesstier.resources.academy_middlegame_fund_open_file_option2
import app.chesstier.resources.academy_middlegame_fund_open_file_option3
import app.chesstier.resources.academy_middlegame_fund_open_file_title
import app.chesstier.resources.academy_middlegame_fund_outpost_explanation
import app.chesstier.resources.academy_middlegame_fund_outpost_intro
import app.chesstier.resources.academy_middlegame_fund_outpost_option1
import app.chesstier.resources.academy_middlegame_fund_outpost_option2
import app.chesstier.resources.academy_middlegame_fund_outpost_option3
import app.chesstier.resources.academy_middlegame_fund_outpost_title
import app.chesstier.resources.academy_middlegame_imb_bishop_pair_explanation
import app.chesstier.resources.academy_middlegame_imb_bishop_pair_intro
import app.chesstier.resources.academy_middlegame_imb_bishop_pair_option1
import app.chesstier.resources.academy_middlegame_imb_bishop_pair_option2
import app.chesstier.resources.academy_middlegame_imb_bishop_pair_option3
import app.chesstier.resources.academy_middlegame_imb_bishop_pair_title
import app.chesstier.resources.academy_middlegame_imb_space_explanation
import app.chesstier.resources.academy_middlegame_imb_space_intro
import app.chesstier.resources.academy_middlegame_imb_space_option1
import app.chesstier.resources.academy_middlegame_imb_space_option2
import app.chesstier.resources.academy_middlegame_imb_space_option3
import app.chesstier.resources.academy_middlegame_imb_space_title
import app.chesstier.resources.academy_middlegame_struct_benoni_explanation
import app.chesstier.resources.academy_middlegame_struct_benoni_intro
import app.chesstier.resources.academy_middlegame_struct_benoni_option1
import app.chesstier.resources.academy_middlegame_struct_benoni_option2
import app.chesstier.resources.academy_middlegame_struct_benoni_option3
import app.chesstier.resources.academy_middlegame_struct_benoni_title
import app.chesstier.resources.academy_middlegame_struct_carlsbad_explanation
import app.chesstier.resources.academy_middlegame_struct_carlsbad_intro
import app.chesstier.resources.academy_middlegame_struct_carlsbad_option1
import app.chesstier.resources.academy_middlegame_struct_carlsbad_option2
import app.chesstier.resources.academy_middlegame_struct_carlsbad_option3
import app.chesstier.resources.academy_middlegame_struct_carlsbad_title
import app.chesstier.resources.academy_middlegame_struct_d5_hole_explanation
import app.chesstier.resources.academy_middlegame_struct_d5_hole_intro
import app.chesstier.resources.academy_middlegame_struct_d5_hole_option1
import app.chesstier.resources.academy_middlegame_struct_d5_hole_option2
import app.chesstier.resources.academy_middlegame_struct_d5_hole_option3
import app.chesstier.resources.academy_middlegame_struct_d5_hole_title
import app.chesstier.resources.academy_middlegame_struct_french_chain_explanation
import app.chesstier.resources.academy_middlegame_struct_french_chain_intro
import app.chesstier.resources.academy_middlegame_struct_french_chain_option1
import app.chesstier.resources.academy_middlegame_struct_french_chain_option2
import app.chesstier.resources.academy_middlegame_struct_french_chain_option3
import app.chesstier.resources.academy_middlegame_struct_french_chain_title
import app.chesstier.resources.academy_middlegame_struct_hanging_explanation
import app.chesstier.resources.academy_middlegame_struct_hanging_intro
import app.chesstier.resources.academy_middlegame_struct_hanging_option1
import app.chesstier.resources.academy_middlegame_struct_hanging_option2
import app.chesstier.resources.academy_middlegame_struct_hanging_option3
import app.chesstier.resources.academy_middlegame_struct_hanging_title
import app.chesstier.resources.academy_middlegame_struct_hedgehog_explanation
import app.chesstier.resources.academy_middlegame_struct_hedgehog_intro
import app.chesstier.resources.academy_middlegame_struct_hedgehog_option1
import app.chesstier.resources.academy_middlegame_struct_hedgehog_option2
import app.chesstier.resources.academy_middlegame_struct_hedgehog_option3
import app.chesstier.resources.academy_middlegame_struct_hedgehog_title
import app.chesstier.resources.academy_middlegame_struct_iqp_explanation
import app.chesstier.resources.academy_middlegame_struct_iqp_intro
import app.chesstier.resources.academy_middlegame_struct_iqp_option1
import app.chesstier.resources.academy_middlegame_struct_iqp_option2
import app.chesstier.resources.academy_middlegame_struct_iqp_option3
import app.chesstier.resources.academy_middlegame_struct_iqp_title
import app.chesstier.resources.academy_middlegame_struct_kings_indian_explanation
import app.chesstier.resources.academy_middlegame_struct_kings_indian_intro
import app.chesstier.resources.academy_middlegame_struct_kings_indian_option1
import app.chesstier.resources.academy_middlegame_struct_kings_indian_option2
import app.chesstier.resources.academy_middlegame_struct_kings_indian_option3
import app.chesstier.resources.academy_middlegame_struct_kings_indian_title
import app.chesstier.resources.academy_middlegame_struct_maroczy_explanation
import app.chesstier.resources.academy_middlegame_struct_maroczy_intro
import app.chesstier.resources.academy_middlegame_struct_maroczy_option1
import app.chesstier.resources.academy_middlegame_struct_maroczy_option2
import app.chesstier.resources.academy_middlegame_struct_maroczy_option3
import app.chesstier.resources.academy_middlegame_struct_maroczy_title
import app.chesstier.resources.academy_middlegame_struct_stonewall_explanation
import app.chesstier.resources.academy_middlegame_struct_stonewall_intro
import app.chesstier.resources.academy_middlegame_struct_stonewall_option1
import app.chesstier.resources.academy_middlegame_struct_stonewall_option2
import app.chesstier.resources.academy_middlegame_struct_stonewall_option3
import app.chesstier.resources.academy_middlegame_struct_stonewall_title
import app.chesstier.resources.academy_middlegame_title
import org.jetbrains.compose.resources.StringResource

/** pt-BR text of one lesson, in the strings file (`academy_middlegame_<id>_*`). */
class LessonTexts(
    val title: StringResource,
    val intro: StringResource,
    val options: List<StringResource>,
    val explanation: StringResource,
)

object MiddlegameTexts {
    private val byId: Map<String, LessonTexts> = mapOf(
        "fund-open-file" to LessonTexts(
            title = Res.string.academy_middlegame_fund_open_file_title,
            intro = Res.string.academy_middlegame_fund_open_file_intro,
            options = listOf(Res.string.academy_middlegame_fund_open_file_option1, Res.string.academy_middlegame_fund_open_file_option2, Res.string.academy_middlegame_fund_open_file_option3),
            explanation = Res.string.academy_middlegame_fund_open_file_explanation,
        ),
        "fund-outpost" to LessonTexts(
            title = Res.string.academy_middlegame_fund_outpost_title,
            intro = Res.string.academy_middlegame_fund_outpost_intro,
            options = listOf(Res.string.academy_middlegame_fund_outpost_option1, Res.string.academy_middlegame_fund_outpost_option2, Res.string.academy_middlegame_fund_outpost_option3),
            explanation = Res.string.academy_middlegame_fund_outpost_explanation,
        ),
        "imb-bishop-pair" to LessonTexts(
            title = Res.string.academy_middlegame_imb_bishop_pair_title,
            intro = Res.string.academy_middlegame_imb_bishop_pair_intro,
            options = listOf(Res.string.academy_middlegame_imb_bishop_pair_option1, Res.string.academy_middlegame_imb_bishop_pair_option2, Res.string.academy_middlegame_imb_bishop_pair_option3),
            explanation = Res.string.academy_middlegame_imb_bishop_pair_explanation,
        ),
        "imb-space" to LessonTexts(
            title = Res.string.academy_middlegame_imb_space_title,
            intro = Res.string.academy_middlegame_imb_space_intro,
            options = listOf(Res.string.academy_middlegame_imb_space_option1, Res.string.academy_middlegame_imb_space_option2, Res.string.academy_middlegame_imb_space_option3),
            explanation = Res.string.academy_middlegame_imb_space_explanation,
        ),
        "struct-iqp" to LessonTexts(
            title = Res.string.academy_middlegame_struct_iqp_title,
            intro = Res.string.academy_middlegame_struct_iqp_intro,
            options = listOf(Res.string.academy_middlegame_struct_iqp_option1, Res.string.academy_middlegame_struct_iqp_option2, Res.string.academy_middlegame_struct_iqp_option3),
            explanation = Res.string.academy_middlegame_struct_iqp_explanation,
        ),
        "struct-hanging" to LessonTexts(
            title = Res.string.academy_middlegame_struct_hanging_title,
            intro = Res.string.academy_middlegame_struct_hanging_intro,
            options = listOf(Res.string.academy_middlegame_struct_hanging_option1, Res.string.academy_middlegame_struct_hanging_option2, Res.string.academy_middlegame_struct_hanging_option3),
            explanation = Res.string.academy_middlegame_struct_hanging_explanation,
        ),
        "struct-carlsbad" to LessonTexts(
            title = Res.string.academy_middlegame_struct_carlsbad_title,
            intro = Res.string.academy_middlegame_struct_carlsbad_intro,
            options = listOf(Res.string.academy_middlegame_struct_carlsbad_option1, Res.string.academy_middlegame_struct_carlsbad_option2, Res.string.academy_middlegame_struct_carlsbad_option3),
            explanation = Res.string.academy_middlegame_struct_carlsbad_explanation,
        ),
        "struct-french-chain" to LessonTexts(
            title = Res.string.academy_middlegame_struct_french_chain_title,
            intro = Res.string.academy_middlegame_struct_french_chain_intro,
            options = listOf(Res.string.academy_middlegame_struct_french_chain_option1, Res.string.academy_middlegame_struct_french_chain_option2, Res.string.academy_middlegame_struct_french_chain_option3),
            explanation = Res.string.academy_middlegame_struct_french_chain_explanation,
        ),
        "struct-maroczy" to LessonTexts(
            title = Res.string.academy_middlegame_struct_maroczy_title,
            intro = Res.string.academy_middlegame_struct_maroczy_intro,
            options = listOf(Res.string.academy_middlegame_struct_maroczy_option1, Res.string.academy_middlegame_struct_maroczy_option2, Res.string.academy_middlegame_struct_maroczy_option3),
            explanation = Res.string.academy_middlegame_struct_maroczy_explanation,
        ),
        "struct-kings-indian" to LessonTexts(
            title = Res.string.academy_middlegame_struct_kings_indian_title,
            intro = Res.string.academy_middlegame_struct_kings_indian_intro,
            options = listOf(Res.string.academy_middlegame_struct_kings_indian_option1, Res.string.academy_middlegame_struct_kings_indian_option2, Res.string.academy_middlegame_struct_kings_indian_option3),
            explanation = Res.string.academy_middlegame_struct_kings_indian_explanation,
        ),
        "struct-hedgehog" to LessonTexts(
            title = Res.string.academy_middlegame_struct_hedgehog_title,
            intro = Res.string.academy_middlegame_struct_hedgehog_intro,
            options = listOf(Res.string.academy_middlegame_struct_hedgehog_option1, Res.string.academy_middlegame_struct_hedgehog_option2, Res.string.academy_middlegame_struct_hedgehog_option3),
            explanation = Res.string.academy_middlegame_struct_hedgehog_explanation,
        ),
        "struct-d5-hole" to LessonTexts(
            title = Res.string.academy_middlegame_struct_d5_hole_title,
            intro = Res.string.academy_middlegame_struct_d5_hole_intro,
            options = listOf(Res.string.academy_middlegame_struct_d5_hole_option1, Res.string.academy_middlegame_struct_d5_hole_option2, Res.string.academy_middlegame_struct_d5_hole_option3),
            explanation = Res.string.academy_middlegame_struct_d5_hole_explanation,
        ),
        "struct-benoni" to LessonTexts(
            title = Res.string.academy_middlegame_struct_benoni_title,
            intro = Res.string.academy_middlegame_struct_benoni_intro,
            options = listOf(Res.string.academy_middlegame_struct_benoni_option1, Res.string.academy_middlegame_struct_benoni_option2, Res.string.academy_middlegame_struct_benoni_option3),
            explanation = Res.string.academy_middlegame_struct_benoni_explanation,
        ),
        "struct-stonewall" to LessonTexts(
            title = Res.string.academy_middlegame_struct_stonewall_title,
            intro = Res.string.academy_middlegame_struct_stonewall_intro,
            options = listOf(Res.string.academy_middlegame_struct_stonewall_option1, Res.string.academy_middlegame_struct_stonewall_option2, Res.string.academy_middlegame_struct_stonewall_option3),
            explanation = Res.string.academy_middlegame_struct_stonewall_explanation,
        ),
        "calc-candidates" to LessonTexts(
            title = Res.string.academy_middlegame_calc_candidates_title,
            intro = Res.string.academy_middlegame_calc_candidates_intro,
            options = listOf(Res.string.academy_middlegame_calc_candidates_option1, Res.string.academy_middlegame_calc_candidates_option2, Res.string.academy_middlegame_calc_candidates_option3),
            explanation = Res.string.academy_middlegame_calc_candidates_explanation,
        ),
        "calc-staged" to LessonTexts(
            title = Res.string.academy_middlegame_calc_staged_title,
            intro = Res.string.academy_middlegame_calc_staged_intro,
            options = listOf(Res.string.academy_middlegame_calc_staged_option1, Res.string.academy_middlegame_calc_staged_option2, Res.string.academy_middlegame_calc_staged_option3),
            explanation = Res.string.academy_middlegame_calc_staged_explanation,
        ),
    )

    fun of(lessonId: String): LessonTexts? = byId[lessonId]
}

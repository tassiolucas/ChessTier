package app.chesstier.training.learn

enum class Medal { BRONZE, SILVER, GOLD }

/** Domínio de uma abertura pelas estrelas dos capítulos (AC-ACA-24). */
object ChapterMastery {
    /** [stars] tem uma entrada por capítulo (0 = ainda não feito). Sem capítulos, sem medalha. */
    fun of(stars: List<Int>): Medal? = when {
        stars.isEmpty() || stars.any { it < 1 } -> null
        stars.all { it >= 3 } -> Medal.GOLD
        stars.all { it >= 2 } -> Medal.SILVER
        else -> Medal.BRONZE
    }
}

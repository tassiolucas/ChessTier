package app.chesstier.training.session

/**
 * Which training pack belongs to which theme of the Academia (#456). The middlegame and endgame areas keep their own
 * lesson ids; the packs (#446) are named after the idea. A theme with no entry has no "Treinar" button.
 */
object TrainingThemes {
    private val middlegame = mapOf(
        "fund-open-file" to "coluna-aberta-torre",
        "fund-outpost" to "casa-forte-cavalo",
        "struct-iqp" to "peao-isolado-atividade",
        "imb-bishop-pair" to "par-de-bispos",
        "imb-space" to "vantagem-de-espaco",
        "struct-hanging" to "peoes-pendurados",
        "struct-carlsbad" to "ataque-de-minoria",
        "struct-french-chain" to "ataque-a-base-da-cadeia",
        "struct-maroczy" to "aperto-de-maroczy",
        "calc-candidates" to "lances-candidatos",
        "calc-staged" to "calculo-por-etapas",
    )
    private val endgames = mapOf(
        "krk" to "mate-de-torre",
        "square" to "regra-do-quadrado",
        "opposition" to "rei-peao-oposicao",
        "kqk" to "mate-de-dama",
        "k2rk" to "mate-de-duas-torres",
        "keysquares" to "casas-chave-peao",
        "lucena" to "posicao-de-lucena",
        "philidor" to "posicao-de-philidor",
        "wrongbishop" to "bispo-errado",
        "queenvspawn" to "dama-contra-peao",
    )

    /** Pack id for [lessonId] in [track]; null when the theme has no pack (or the track is the openings). */
    fun packFor(track: TrainingTrack, lessonId: String): String? = when (track) {
        TrainingTrack.MIDDLEGAME -> middlegame[lessonId]
        TrainingTrack.ENDGAMES -> endgames[lessonId]
        TrainingTrack.OPENINGS -> null
    }
}

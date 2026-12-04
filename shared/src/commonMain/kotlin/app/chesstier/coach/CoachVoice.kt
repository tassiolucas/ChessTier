package app.chesstier.coach

/** Jeito de falar da personagem. Fica em `shared` porque o diretor e o redator de falas leem daqui. */
data class CoachVoice(
    /** 0 = seca e técnica, 1 = muito acolhedora. */
    val warmth: Float = 0.7f,
    /** 0 = sem piadas, 1 = brinca o tempo todo. */
    val humor: Float = 0.4f,
    /** 0 = deixa passar, 1 = aponta cada imprecisão. */
    val strictness: Float = 0.5f,
)

/** Dados não visuais da personagem (o retrato fica no app). */
data class CoachPersona(
    val id: String,
    val name: String,
    val feminine: Boolean = true,
    val voice: CoachVoice = CoachVoice(),
    /** O banco de frases tem opinião, correção e peça pendurada (#241); sem ele o diretor não as pede. */
    val opinionBank: Boolean = false,
) {
    /** Toda intenção é falada. As opiniões da Sarah voltaram a ter voz (AC-VOZ-15, #756; revoga o só-texto do #259). */
    @Suppress("UNUSED_PARAMETER")
    fun speaksAloud(intent: app.chesstier.coach.director.Intent): Boolean = true

    /** A opinião que não tem clipe no pacote sai pelo TTS em vez de ficar muda (AC-VOZ-15); o resto da Sarah nunca usa o TTS (AC-VOZ-01). */
    fun ttsWhenNoClip(intent: app.chesstier.coach.director.Intent): Boolean = opinionBank && intent in OPINION_BANK_INTENTS
}

private val OPINION_BANK_INTENTS = setOf(
    app.chesstier.coach.director.Intent.OPINION, app.chesstier.coach.director.Intent.CORRECT_FIRST,
    app.chesstier.coach.director.Intent.CORRECT_AGAIN, app.chesstier.coach.director.Intent.CORRECT_ACK,
    app.chesstier.coach.director.Intent.HANGING,
)

object CoachPersonas {
    val Lia = CoachPersona("lia", "Lia", feminine = true, voice = CoachVoice(warmth = 0.75f, humor = 0.45f, strictness = 0.5f))
    val Phael = CoachPersona("phael", "Phael", feminine = false, voice = CoachVoice(warmth = 0.70f, humor = 0.55f, strictness = 0.50f))
    /** Sarah (#259): só o banco de opinião e o texto no balão; ainda não é escolhível na UI. */
    val Sarah = CoachPersona("sarah", "Sarah", feminine = true, voice = CoachVoice(warmth = 0.75f, humor = 0.4f, strictness = 0.5f), opinionBank = true)
    /** Raffi (andar 2, #583; spec 9, I11): traços da tabela da spec (0,70 / 0,50 / 0,45), masculino. Só texto: sem voz gravada (AC-VOZ-16). */
    val Raffi = CoachPersona("raffi", "Raffi", feminine = false, voice = CoachVoice(warmth = 0.70f, humor = 0.50f, strictness = 0.45f))
    /** Carol (andar 3, #583; spec 9, I11): traços da tabela da spec (0,70 / 0,45 / 0,55), feminina. Só texto: sem voz gravada (AC-VOZ-16). */
    val Carol = CoachPersona("carol", "Carol", feminine = true, voice = CoachVoice(warmth = 0.70f, humor = 0.45f, strictness = 0.55f))
    /** Roberto (andar 4, #583; spec 9, I11): traços da tabela da spec (0,60 / 0,40 / 0,65), masculino. Só texto: sem voz gravada (AC-VOZ-16). */
    val Roberto = CoachPersona("roberto", "Roberto", feminine = false, voice = CoachVoice(warmth = 0.60f, humor = 0.40f, strictness = 0.65f))
    /** Lygia (andar 5, #583; spec 9, I11): traços da tabela da spec (0,65 / 0,55 / 0,55), feminina. Só texto: sem voz gravada (AC-VOZ-16). */
    val Lygia = CoachPersona("lygia", "Lygia", feminine = true, voice = CoachVoice(warmth = 0.65f, humor = 0.55f, strictness = 0.55f))
    /** Vitor (andar 6, #583; spec 9, I11): traços da tabela da spec (0,55 / 0,40 / 0,60), masculino. Só texto: sem voz gravada (AC-VOZ-16). */
    val Vitor = CoachPersona("vitor", "Vitor", feminine = false, voice = CoachVoice(warmth = 0.55f, humor = 0.40f, strictness = 0.60f))
    /** Kamila (andar 7, #583; spec 9, I11): traços da tabela da spec (0,60 / 0,35 / 0,60), feminina. Só texto: sem voz gravada (AC-VOZ-16). */
    val Kamila = CoachPersona("kamila", "Kamila", feminine = true, voice = CoachVoice(warmth = 0.60f, humor = 0.35f, strictness = 0.60f))
    /** Laura (andar 8, #583; spec 9, I11): traços da tabela da spec (0,60 / 0,45 / 0,65), feminina. Só texto: sem voz gravada (AC-VOZ-16). */
    val Laura = CoachPersona("laura", "Laura", feminine = true, voice = CoachVoice(warmth = 0.60f, humor = 0.45f, strictness = 0.65f))
    /** Thiele (andar 9, #583; spec 9, I11): traços da tabela da spec (0,65 / 0,50 / 0,60), feminina. Só texto: sem voz gravada (AC-VOZ-16). */
    val Thiele = CoachPersona("thiele", "Thiele", feminine = true, voice = CoachVoice(warmth = 0.65f, humor = 0.50f, strictness = 0.60f))
    /** Igor (andar 10, #583; spec 9, I11): traços da tabela da spec (0,50 / 0,40 / 0,70), masculino. Só texto: sem voz gravada (AC-VOZ-16). */
    val Igor = CoachPersona("igor", "Igor", feminine = false, voice = CoachVoice(warmth = 0.50f, humor = 0.40f, strictness = 0.70f))
    /** Raphael (andar 11, #583; spec 9, I11): traços da tabela da spec (0,40 / 0,30 / 0,75), masculino. Só texto: sem voz gravada (AC-VOZ-16). */
    val Raphael = CoachPersona("raphael", "Raphael", feminine = false, voice = CoachVoice(warmth = 0.40f, humor = 0.30f, strictness = 0.75f))
    /** Fabiano (andar 12, #583; spec 9, I11): traços da tabela da spec (0,35 / 0,20 / 0,80), masculino. Só texto: sem voz gravada (AC-VOZ-16). */
    val Fabiano = CoachPersona("fabiano", "Fabiano", feminine = false, voice = CoachVoice(warmth = 0.35f, humor = 0.20f, strictness = 0.80f))
    /** Coaches escolhíveis; a Sarah e os tutores dos andares ficam fora (não são escolhíveis na UI). */
    val all = listOf(Phael, Lia)
    /** Tutores dos andares com persona própria (#583, um andar por PR); os demais ainda caem na Lia em [byId]. */
    val tutors = listOf(Sarah, Raffi, Carol, Roberto, Lygia, Vitor, Kamila, Laura, Thiele, Igor, Raphael, Fabiano)
    fun byId(id: String?): CoachPersona = (all + tutors).firstOrNull { it.id == id } ?: Lia
}

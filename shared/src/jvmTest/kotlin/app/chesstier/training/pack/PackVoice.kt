package app.chesstier.training.pack

/** The Academy has no character: pack texts use a neutral voice, without "Sarah" nor first person. */
object PackVoice {
    private const val WORDS = "sarah|eu|me|comigo|meus?|minhas?|nós|nossos?|nossas?|vou|vamos"

    /** Whole words only; `\b` is not reliable for accented letters, so use letter look-arounds. */
    val FIRST_PERSON = Regex("""(?<!\p{L})($WORDS)(?!\p{L})""", RegexOption.IGNORE_CASE)

    fun violations(text: String): List<String> = FIRST_PERSON.findAll(text).map { it.value }.toList()
}

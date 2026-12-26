package app.chesstier.openings.book

/**
 * Which ficha a name of the book's catalog belongs to (#467). The book names a ficha only at the last position of each of its lines, so a game
 * that takes another move order (London with 2.Bf4 before Nf3) or stops short of the end of the line is named by the catalog alone, as
 * "Sistema London Acelerado" or "Ruy Lopez, Defesa Morphy". The family is what these names share with the ficha: its name, and the name in
 * parentheses ("Abertura Espanhola (Ruy Lopez)"). The longest one found in the name wins; two fichas tied on it match nothing. A pack whose title
 * does not say what the catalog says has its catalog names listed whole in [OpeningCatalogNames].
 */
class OpeningFamilies(titles: Map<String, String>, aliases: Map<String, List<String>> = emptyMap()) {
    private class Core(val text: String, val studyId: String)

    /** The whole names a catalog position can have for a pack ([OpeningCatalogNames]): equal, never "contains". */
    private val exact: Map<String, Set<String>> =
        aliases.flatMap { (id, names) -> names.map { normalize(it) to id } }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }

    private val cores: List<Core> = titles.flatMap { (id, title) -> coresOf(title).map { Core(it, id) } }.sortedByDescending { it.text.length }

    /** The ficha id a catalog [name] belongs to, or null. */
    fun match(name: String): String? {
        val text = normalize(name)
        exact[text]?.let { ids -> return ids.singleOrNull() }
        val best = cores.firstOrNull { containsWord(text, it.text) } ?: return null
        val tied = cores.filter { it.text.length == best.text.length && containsWord(text, it.text) }.map { it.studyId }.toSet()
        return best.studyId.takeIf { tied.size == 1 }
    }

    companion object {
        private const val MIN_CORE = 5

        /** The names a title answers to: without the parenthesis, and each parenthesis. Move labels ("1.b3") and very short words are not names. */
        fun coresOf(title: String): List<String> {
            val inside = Regex("""\(([^)]*)\)""").findAll(title).map { it.groupValues[1] }.toList()
            val outside = title.replace(Regex("""\([^)]*\)"""), " ")
            return (listOf(outside) + inside).map(::normalize).filter { it.length >= MIN_CORE && it.none(Char::isDigit) }.distinct()
        }

        /** Lower case, no accents, single spaces: "Defesa Índia do Rei" and "defesa india do rei" are one name. */
        internal fun normalize(text: String): String {
            val plain = text.lowercase().map { c ->
                when (c) {
                    'á', 'à', 'â', 'ã', 'ä' -> 'a'
                    'é', 'è', 'ê', 'ë' -> 'e'
                    'í', 'ì', 'î', 'ï' -> 'i'
                    'ó', 'ò', 'ô', 'õ', 'ö' -> 'o'
                    'ú', 'ù', 'û', 'ü' -> 'u'
                    'ç' -> 'c'
                    else -> c
                }
            }.joinToString("")
            return plain.split(' ').filter { it.isNotEmpty() }.joinToString(" ")
        }

        private fun containsWord(text: String, word: String): Boolean {
            var from = 0
            while (true) {
                val at = text.indexOf(word, from)
                if (at < 0) return false
                val before = text.getOrNull(at - 1)
                val after = text.getOrNull(at + word.length)
                if ((before == null || !before.isLetterOrDigit()) && (after == null || !after.isLetterOrDigit())) return true
                from = at + 1
            }
        }
    }
}

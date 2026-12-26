package app.chesstier.analysis

/**
 * Tradução dos nomes de abertura do Lichess (inglês) para pt-BR, por tabela: frases fixas, o substantivo
 * principal (Defense → Defesa) e adjetivos. Nome próprio (Najdorf) passa como está; nunca devolve vazio.
 */
object OpeningNames {
    private class Head(val pt: String, val feminine: Boolean)
    private class Adj(val masculine: String, val feminine: String = masculine)

    fun translate(english: String): String {
        val parts = english.split(": ", ", ").map { translateSegment(it.trim()) }.filter { it.isNotBlank() }
        return parts.joinToString(", ").ifBlank { english }
    }

    private fun translateSegment(segment: String): String {
        val chunks = chunk(segment.split(' ').filter { it.isNotEmpty() })
        val headAt = chunks.indexOfFirst { it is Chunk.Raw && HEADS.containsKey(it.word) }
        if (headAt < 0) return chunks.withIndex().joinToString(" ") { (i, c) ->
            // Já em pt-BR ("Sistema London"): traduzir de novo não pode virar "Sistema de Londres" (a tradução é idempotente).
            if (c is Chunk.Raw && c.word == LONDON && (chunks.getOrNull(i - 1) as? Chunk.Raw)?.word == "Sistema") LONDON else render(c, feminine = false)
        }
        val headWord = (chunks[headAt] as Chunk.Raw).word
        val head = HEADS.getValue(headWord)
        val rest = chunks.filterIndexed { i, _ -> i != headAt }
        // #789: o Dono decidiu "Sistema London" no app inteiro (nunca "de Londres"), e o nome vem colado ao "Sistema":
        // "Accelerated London System" → "Sistema London Acelerado". "London Defense" (Grob, Escocesa) segue "Defesa de Londres".
        val (london, others) = if (headWord == "System") rest.partition { it is Chunk.Raw && it.word == LONDON } else emptyList<Chunk>() to rest
        val words = london.map { LONDON } + others.map { render(it, head.feminine) }
        return (listOf(head.pt) + words).joinToString(" ")
    }

    /** Agrupa palavras em frases fixas (a mais longa vence); o resto fica cru. */
    private fun chunk(words: List<String>): List<Chunk> {
        val out = mutableListOf<Chunk>()
        var i = 0
        while (i < words.size) {
            val len = (minOf(4, words.size - i) downTo 2).firstOrNull { PHRASES.containsKey(words.subList(i, i + it).joinToString(" ")) }
            if (len != null) {
                out += Chunk.Done(PHRASES.getValue(words.subList(i, i + len).joinToString(" ")))
                i += len
            } else {
                out += Chunk.Raw(words[i]); i++
            }
        }
        return out
    }

    private sealed interface Chunk {
        class Done(val text: String) : Chunk
        class Raw(val word: String) : Chunk
    }

    private fun render(chunk: Chunk, feminine: Boolean): String = when (chunk) {
        is Chunk.Done -> chunk.text
        is Chunk.Raw -> chunk.word.split('-').joinToString("-") { part -> renderWord(part, feminine) }
    }

    private fun renderWord(raw: String, feminine: Boolean): String {
        val core = raw.trim('(', ')', ',')
        val adj = ADJECTIVES[core]
        val pt = when {
            adj != null -> if (feminine) adj.feminine else adj.masculine
            else -> core.removeSuffix("'s").removeSuffix("’s")
        }
        return raw.replace(core, pt)
    }

    private const val LONDON = "London"

    private val HEADS = mapOf(
        "Defense" to Head("Defesa", true), "Defence" to Head("Defesa", true),
        "Opening" to Head("Abertura", true), "Game" to Head("Abertura", true),
        "Gambit" to Head("Gambito", false), "Attack" to Head("Ataque", false),
        "System" to Head("Sistema", false), "Variation" to Head("Variante", true),
        "Variations" to Head("Variantes", true), "Countergambit" to Head("Contragambito", false),
        "Counterattack" to Head("Contra-ataque", false), "Line" to Head("Linha", true),
        "Formation" to Head("Formação", true),
    )

    private val PHRASES = mapOf(
        "Queen's Gambit" to "Gambito da Dama", "King's Gambit" to "Gambito do Rei",
        "King's Indian Defense" to "Defesa Índia do Rei", "King's Indian Defence" to "Defesa Índia do Rei",
        "Queen's Indian Defense" to "Defesa Índia da Dama", "King's Indian Attack" to "Ataque Índia do Rei",
        "King's Indian" to "Índia do Rei", "Queen's Indian" to "Índia da Dama",
        "Queen's Pawn Game" to "Abertura do Peão da Dama", "King's Pawn Game" to "Abertura do Peão do Rei",
        "Queen's Pawn Opening" to "Abertura do Peão da Dama", "King's Pawn Opening" to "Abertura do Peão do Rei",
        "Queen's Pawn" to "Peão da Dama", "King's Pawn" to "Peão do Rei",
        "Bishop's Opening" to "Abertura do Bispo", "Ruy Lopez" to "Ruy Lopez",
        "Four Knights Game" to "Abertura dos Quatro Cavalos", "Three Knights Opening" to "Abertura dos Três Cavalos",
        "Two Knights Defense" to "Defesa dos Dois Cavalos", "Four Knights" to "Quatro Cavalos",
        "Three Knights" to "Três Cavalos", "Two Knights" to "Dois Cavalos", "Open Game" to "Jogo Aberto",
        "Knight's Tour" to "Passeio do Cavalo",
    )

    private val ADJECTIVES = mapOf(
        "Sicilian" to Adj("Siciliano", "Siciliana"), "Italian" to Adj("Italiano", "Italiana"),
        "French" to Adj("Francês", "Francesa"), "Spanish" to Adj("Espanhol", "Espanhola"),
        "English" to Adj("Inglês", "Inglesa"), "Dutch" to Adj("Holandês", "Holandesa"),
        "Scotch" to Adj("Escocês", "Escocesa"), "Vienna" to Adj("Vienense"), "Slav" to Adj("Eslavo", "Eslava"),
        "Indian" to Adj("Indiano", "Indiana"), "Russian" to Adj("Russo", "Russa"), "Polish" to Adj("Polonês", "Polonesa"),
        "Hungarian" to Adj("Húngaro", "Húngara"), "Danish" to Adj("Dinamarquês", "Dinamarquesa"),
        "Portuguese" to Adj("Português", "Portuguesa"), "Austrian" to Adj("Austríaco", "Austríaca"),
        "Latvian" to Adj("Letão", "Letã"), "Czech" to Adj("Tcheco", "Tcheca"), "Norwegian" to Adj("Norueguês", "Norueguesa"),
        "Scandinavian" to Adj("Escandinavo", "Escandinava"), "London" to Adj("de Londres"),
        "Catalan" to Adj("Catalão", "Catalã"),
        "Classical" to Adj("Clássico", "Clássica"), "Modern" to Adj("Moderno", "Moderna"),
        "Exchange" to Adj("de Troca"), "Closed" to Adj("Fechado", "Fechada"), "Open" to Adj("Aberto", "Aberta"),
        "Main" to Adj("Principal"), "Normal" to Adj("Normal"), "Advance" to Adj("do Avanço"),
        "Accepted" to Adj("Aceito", "Aceita"), "Declined" to Adj("Recusado", "Recusada"),
        "Accelerated" to Adj("Acelerado", "Acelerada"), "Deferred" to Adj("Adiado", "Adiada"),
        "Delayed" to Adj("Adiado", "Adiada"), "Ultra-Delayed" to Adj("Muito Adiado", "Muito Adiada"),
        "Symmetrical" to Adj("Simétrico", "Simétrica"), "Orthodox" to Adj("Ortodoxo", "Ortodoxa"),
        "Traditional" to Adj("Tradicional"), "Reversed" to Adj("Invertido", "Invertida"),
        "Fianchetto" to Adj("Fianqueto"), "with" to Adj("com"), "and" to Adj("e"), "Center" to Adj("do Centro"),
        "Central" to Adj("Central"), "Four" to Adj("Quatro"), "Two" to Adj("Dois", "Duas"), "Three" to Adj("Três"),
        "Knights" to Adj("Cavalos"), "Knight" to Adj("Cavalo"), "Bishop" to Adj("Bispo"), "Bishop's" to Adj("do Bispo"),
        "Pawn" to Adj("Peão"), "Pawns" to Adj("Peões"), "Queen" to Adj("Dama"), "King" to Adj("Rei"),
        "Queen's" to Adj("da Dama"), "King's" to Adj("do Rei"), "Old" to Adj("Antigo", "Antiga"),
        "Quiet" to Adj("Tranquilo", "Tranquila"), "Double" to Adj("Duplo", "Dupla"), "Wing" to Adj("de Flanco"),
        "Positional" to Adj("Posicional"), "Retreat" to Adj("de Recuo"), "Semi" to Adj("Semi"),
        "Poisoned" to Adj("Envenenado", "Envenenada"), "Opening" to Adj("Abertura"), "The" to Adj(""),
    )
}

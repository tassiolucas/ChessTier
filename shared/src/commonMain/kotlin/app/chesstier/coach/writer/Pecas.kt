package app.chesstier.coach.writer

import app.chesstier.insight.PieceType

/**
 * Português das peças: nome, gênero e as formas que as frases usam.
 * Peão, cavalo, bispo e rei são masculinos; torre e dama, femininos.
 */
object Pecas {
    fun nome(p: PieceType): String = when (p) {
        PieceType.PAWN -> "peão"
        PieceType.KNIGHT -> "cavalo"
        PieceType.BISHOP -> "bispo"
        PieceType.ROOK -> "torre"
        PieceType.QUEEN -> "dama"
        PieceType.KING -> "rei"
    }

    fun plural(p: PieceType): String = when (p) {
        PieceType.PAWN -> "peões"
        PieceType.KING -> "reis"
        else -> nome(p) + "s"
    }

    fun feminina(p: PieceType): Boolean = p == PieceType.ROOK || p == PieceType.QUEEN

    /** "o bispo" / "a dama". */
    fun artigo(p: PieceType): String = (if (feminina(p)) "a " else "o ") + nome(p)

    /** "seu bispo" / "sua dama". */
    fun seu(p: PieceType): String = (if (feminina(p)) "sua " else "seu ") + nome(p)

    /** "meu bispo" / "minha dama". */
    fun meu(p: PieceType): String = (if (feminina(p)) "minha " else "meu ") + nome(p)

    enum class Forma { ARTIGO, SEU, MEU }

    /** Lista com artigo: "a torre", "a torre e a dama", "o cavalo, a torre e a dama"; repetidas viram "as duas torres". */
    fun lista(pecas: List<PieceType>, forma: Forma = Forma.ARTIGO): String {
        val itens = pecas.groupBy { it }.map { (p, iguais) ->
            if (iguais.size == 1) item(p, forma) else itemPlural(p, iguais.size, forma)
        }
        return when (itens.size) {
            0 -> ""
            1 -> itens[0]
            else -> itens.dropLast(1).joinToString(", ") + " e " + itens.last()
        }
    }

    private fun item(p: PieceType, forma: Forma) = when (forma) {
        Forma.ARTIGO -> artigo(p)
        Forma.SEU -> seu(p)
        Forma.MEU -> meu(p)
    }

    private fun itemPlural(p: PieceType, n: Int, forma: Forma): String {
        val numero = when (n) {
            2 -> if (feminina(p)) "duas" else "dois"
            3 -> "três"
            else -> n.toString()
        }
        val det = when (forma) {
            Forma.ARTIGO -> if (feminina(p)) "as" else "os"
            Forma.SEU -> if (feminina(p)) "suas" else "seus"
            Forma.MEU -> if (feminina(p)) "minhas" else "meus"
        }
        return "$det $numero ${plural(p)}"
    }
}

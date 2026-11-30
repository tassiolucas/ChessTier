package app.chesstier.academy

import app.chesstier.academy.endgames.EndgameCatalog
import app.chesstier.academy.middlegame.MiddlegameCatalog
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.insight.Concept
import app.chesstier.navigation.Destination

/** O botão "Ver lição: Garfo" da revisão: o texto e para onde ele leva. */
data class AcademyChip(val label: String, val destination: Destination.FullScreen)

/**
 * Motivo → item da Academia (spec #561, seção 4, I7 #579). O chip só existe com destino real: conceito sem item na Academia,
 * ou item que o catálogo não tem, não gera chip. Mate (sem tema genérico no catálogo de táticas) e as aulas de conceito
 * (`Lesson`, sem tela que abra uma aula avulsa) ficam sem chip por enquanto.
 */
object AcademyLinks {
    private fun theme(key: String) = Destination.AcademyTacticsPlay("theme:$key")
    private fun middlegame(id: String) = Destination.AcademyArea(AcademyAreaId.MIDDLEGAME.key, id)
    private fun endgame(id: String) = Destination.AcademyArea(AcademyAreaId.ENDGAMES.key, id)

    val table: Map<Concept, Destination.FullScreen> = mapOf(
        Concept.FORK to theme("fork"),
        Concept.PIN to theme("pin"),
        Concept.SKEWER to theme("skewer"),
        Concept.DISCOVERED_ATTACK to theme("discoveredAttack"),
        Concept.CAPTURES_HANGING to theme("hangingPiece"),
        Concept.MISSED_HANGING to theme("hangingPiece"),
        Concept.HANGS_PIECE to theme("hangingPiece"),
        Concept.ROOK_OPEN_FILE to middlegame("fund-open-file"),
        Concept.SEMI_OPEN_FILE to middlegame("fund-open-file"),
        Concept.KNIGHT_OUTPOST to middlegame("fund-outpost"),
        Concept.BISHOP_PAIR_GAINED to middlegame("imb-bishop-pair"),
        Concept.ISOLATES_ENEMY_PAWN to middlegame("struct-iqp"),
        Concept.OPPOSITION to endgame("opposition"),
        Concept.SQUARE_RULE to endgame("square"),
        Concept.LUCENA_BRIDGE to endgame("lucena"),
        Concept.PHILIDOR_DEFENSE to endgame("philidor"),
    )

    /** O chip leva o nome que a lição tem na Academia (#627), quando difere do termo do glossário ("peça solta" x "Peça pendurada"). */
    private val LESSON_NAMES = mapOf(
        Concept.CAPTURES_HANGING to "peça pendurada",
        Concept.MISSED_HANGING to "peça pendurada",
        Concept.HANGS_PIECE to "peça pendurada",
    )

    /** O destino tem conteúdo de verdade? */
    fun exists(d: Destination): Boolean = when (d) {
        is Destination.AcademyTacticsPlay -> d.mode.startsWith("theme:") && TacticsCatalog.byKey(d.mode.removePrefix("theme:")) != null
        is Destination.AcademyArea -> when (d.areaId) {
            AcademyAreaId.MIDDLEGAME.key -> MiddlegameCatalog.lessons.any { it.id == d.itemId }
            AcademyAreaId.ENDGAMES.key -> d.itemId != null && EndgameCatalog.byId(d.itemId) != null
            else -> false
        }
        else -> false
    }

    /** O chip "Ver lição: <tema>" do conceito, ou null quando ele não tem destino real. Quem oferece é a revisão da partida (#771), nunca a partida. */
    fun chipFor(concept: Concept): AcademyChip? {
        val destination = table[concept]?.takeIf(::exists) ?: return null
        val name = LESSON_NAMES[concept] ?: concept.term
        return AcademyChip("Ver lição: " + name.replaceFirstChar { it.uppercase() }, destination)
    }
}

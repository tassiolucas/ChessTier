package app.chesstier.academy

import app.chesstier.academy.endgames.EndgameCatalog
import app.chesstier.academy.middlegame.MiddlegameCatalog
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.insight.Concept
import app.chesstier.navigation.Destination

/** O chip "Ver lição: Garfo" sob o balão: o texto e para onde ele leva. */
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

    /** Falas de motivo (T1, T3, T4, erro) e de plano (P1, P2, P6) levam chip; as outras não. */
    private val EVENTS = setOf(
        CommentaryEvent.T1, CommentaryEvent.T3, CommentaryEvent.T4, CommentaryEvent.E1, CommentaryEvent.E2,
        CommentaryEvent.P1, CommentaryEvent.P2, CommentaryEvent.P6,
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

    /**
     * O chip da fala, ou null. [fichaIdFor] acha a ficha de abertura pelo nome do livro (P6); sem ela, a abertura não gera chip.
     */
    fun chipFor(spec: UtteranceSpec, fichaIdFor: (String) -> String? = { null }): AcademyChip? {
        if (spec.event !in EVENTS) return null
        if (spec.event == CommentaryEvent.P6) return openingChip(spec, fichaIdFor)
        val concept = conceptOf(spec) ?: return null
        val destination = table[concept]?.takeIf(::exists) ?: return null
        val name = LESSON_NAMES[concept] ?: concept.term
        return AcademyChip("Ver lição: " + name.replaceFirstChar { it.uppercase() }, destination)
    }

    private fun conceptOf(spec: UtteranceSpec): Concept? {
        val why = spec.why
        if (spec.event == CommentaryEvent.E1 || spec.event == CommentaryEvent.E2) {
            // Erro: só o que a resposta do adversário ensina (garfo); captura e posição não têm aula própria.
            return (why as? MoveExplanation.AllowsReply)?.reason?.takeIf { it == Concept.FORK }
        }
        return spec.focus?.concept
    }

    private fun openingChip(spec: UtteranceSpec, fichaIdFor: (String) -> String?): AcademyChip? {
        val name = spec.focus?.detail ?: return null
        val id = fichaIdFor(name) ?: return null
        return AcademyChip("Ver lição: " + name.substringBefore(',').substringBefore(':').trim(), Destination.OpeningFicha(id))
    }
}

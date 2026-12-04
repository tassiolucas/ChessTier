package app.chesstier.review

import app.chesstier.academy.AcademyChip
import app.chesstier.academy.AcademyLinks
import app.chesstier.insight.Concept
import app.chesstier.insight.Motif

/**
 * As lições da Academia que um lance-chave da revisão oferece, "Ver lição: <tema>" (AC-REV-10, #771): o motivo do melhor lance
 * confirmado na linha do motor, os conceitos do lance e os que ele deixou passar. Um botão por tema; tema sem lição não gera botão.
 */
object ReviewLessons {
    private val byMotif = mapOf(
        Motif.FORK to Concept.FORK, Motif.PIN to Concept.PIN, Motif.SKEWER to Concept.SKEWER,
        Motif.DISCOVERED to Concept.DISCOVERED_ATTACK, Motif.HANGING to Concept.CAPTURES_HANGING,
    )

    fun chipsFor(moment: KeyMoment): List<AcademyChip> {
        val motif = ReviewExplainer.confirmedMotif(moment)?.motif?.let(byMotif::get)
        val concepts = listOfNotNull(motif) + (moment.conceptIds + moment.missedIds).mapNotNull(Concept::byId)
        return concepts.mapNotNull(AcademyLinks::chipFor).distinctBy { it.destination }
    }
}

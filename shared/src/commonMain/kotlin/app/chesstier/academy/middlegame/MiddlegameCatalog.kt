package app.chesstier.academy.middlegame

import app.chesstier.academy.middlegame.MiddlegameSection.Fundamentals
import app.chesstier.academy.middlegame.MiddlegameSection.Imbalances
import app.chesstier.academy.middlegame.MiddlegameSection.PawnStructures
import app.chesstier.academy.middlegame.MiddlegameSection.PlanningCalculation

/** Lessons written by us (ideas and moves, no book text). To grow: add a row here and its strings `academy_middlegame_<id>_*`. */
object MiddlegameCatalog {
    val lessons: List<MiddlegameLesson> = listOf(
        MiddlegameLesson("fund-open-file", Fundamentals, "r4rk1/pp3ppp/2n1pn2/8/8/2N1PN2/PP3PPP/3R1RK1 w - - 0 1", 0),
        MiddlegameLesson("fund-outpost", Fundamentals, "r2qr1k1/pp3ppp/2n1b3/8/4P3/2N2N2/PP3PPP/R2QR1K1 w - - 0 1", 2, outpost = "d5"),
        MiddlegameLesson("imb-bishop-pair", Imbalances, "r4rk1/pp3ppp/2n1pn2/8/3P4/2B5/PP2BPPP/R4RK1 w - - 0 1", 1),
        MiddlegameLesson("imb-space", Imbalances, "r2qk2r/pp1nbppp/2p1p3/3pP3/3P4/2N2N2/PPP2PPP/R1BQK2R b KQkq - 0 1", 0),
        MiddlegameLesson(
            "struct-iqp", PawnStructures, "r2q1rk1/pp1bbppp/2n1pn2/8/3P4/2N2N2/PP2BPPP/R1BQ1RK1 w - - 0 1", 1,
            PawnStructureTopic.IsolatedQueenPawn,
        ),
        MiddlegameLesson(
            "struct-carlsbad", PawnStructures, "r1bq1rk1/pp1nbppp/2p2n2/3p4/3P4/2NBPN2/PP3PPP/R1BQ1RK1 w - - 0 1", 2,
            PawnStructureTopic.Carlsbad,
        ),
        MiddlegameLesson("calc-candidates", PlanningCalculation, "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", 1),
        MiddlegameLesson("calc-staged", PlanningCalculation, "r1bq1rk1/pp3ppp/2n1pn2/3p4/3P4/2N1PN2/PP3PPP/R1BQ1RK1 w - - 0 1", 0),
    )

    fun bySection(section: MiddlegameSection): List<MiddlegameLesson> = lessons.filter { it.section == section }
}

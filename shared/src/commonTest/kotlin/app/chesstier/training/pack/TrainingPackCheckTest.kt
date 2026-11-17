package app.chesstier.training.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val WHY = "Abre caminho para o bispo e prepara o roque curto."

private fun student(san: String, why: String? = WHY, plan: String? = "Terminar o desenvolvimento.", tags: List<String> = listOf("desenvolvimento")) =
    PackMove(san, why, plan, tags, reply = "As Brancas costumam desenvolver o cavalo.")

private fun opp(san: String) = PackMove(san)

/** White opens, student plays Black: e4 (opp) e5 (student) Nf3 (opp) Nc6 (student). */
private fun pack(
    moves: List<PackMove> = listOf(opp("e4"), student("e5"), opp("Nf3"), student("Nc6")),
    side: PackSide = PackSide.BLACK, schema: Int = 1, id: String = "italiana-pretas", eloMin: Int = 800, eloMax: Int = 1400,
    introWhy: String = "Ocupar o centro com peões e desenvolver as peças rápido.", fen: String? = null,
) = TrainingPack(
    schema, id, "Italiana para as Pretas", PackPhase.OPENING, eloMin, eloMax, side, eco = "C50",
    intro = PackIntro(introWhy, "Desenvolver, roque curto e ...d5."),
    lines = listOf(PackLine("principal", "Linha principal", moves, startFen = fen)),
)

private fun problems(p: TrainingPack) = TrainingPackCheck.problems(p)

class TrainingPackCheckTest {
    @Test fun aCompletePackHasNoProblems() = assertEquals(emptyList(), problems(pack()))

    @Test fun unknownSchemaVersionIsReported() = assertTrue(problems(pack(schema = 2)).any { it.contains("schema") })

    @Test fun badIdAndEloRangeAreReported() {
        assertTrue(problems(pack(id = "Nimzo Índia")).any { it.contains("id") })
        assertTrue(problems(pack(eloMin = 1500, eloMax = 1000)).any { it.contains("elo") })
    }

    @Test fun shortIntroIsReported() = assertTrue(problems(pack(introWhy = "curto")).any { it.contains("intro") })

    @Test fun illegalMoveIsReportedWithItsPly() {
        val p = problems(pack(moves = listOf(opp("e4"), student("e5"), opp("Qh8"))))
        assertTrue(p.any { it.contains("illegal move") && it.contains("Qh8") }, "got $p")
    }

    @Test fun everyStudentMoveNeedsAWhy() {
        val p = problems(pack(moves = listOf(opp("e4"), student("e5", why = null), opp("Nf3"), student("Nc6", why = "  "))))
        assertEquals(2, p.count { it.contains("why") }, "got $p")
    }

    @Test fun studentMoveNeedsPlanAndTags() {
        val p = problems(pack(moves = listOf(opp("e4"), student("e5", plan = null, tags = emptyList()))))
        assertTrue(p.any { it.contains("plan") } && p.any { it.contains("tags") }, "got $p")
    }

    @Test fun opponentMovesNeedNoWhy() = assertEquals(emptyList(), problems(pack(moves = listOf(opp("e4"), student("e5"), opp("Nf3")))))

    @Test fun whoIsTheStudentFollowsTheSideNotTheMoveOrder() {
        // Student has White: e4 is the student's move and needs a why.
        val p = problems(pack(side = PackSide.WHITE, moves = listOf(opp("e4"), opp("e5"))))
        assertTrue(p.any { it.contains("why") }, "got $p")
    }

    @Test fun englishNotationInProseIsReported() {
        val p = problems(pack(moves = listOf(opp("e4"), student("e5", why = "Defende o peão e prepara Nf3 logo depois."))))
        assertTrue(p.any { it.contains("English notation") }, "got $p")
    }

    @Test fun whyShouldBeAFullSentence() {
        val p = problems(pack(moves = listOf(opp("e4"), student("e5", why = "centro e peões ok"))))
        assertTrue(p.any { it.contains("why") }, "got $p")
    }

    @Test fun whyWithoutClosingPunctuationIsReported() {
        val p = problems(pack(moves = listOf(opp("e4"), student("e5", why = "Abre caminho para o bispo e prepara o roque curto"))))
        assertTrue(p.any { it.contains("why") && it.contains("sentence") }, "got $p")
    }

    @Test fun openingPackNeedsAValidEco() {
        assertTrue(problems(pack().copy(eco = null)).any { it.contains("eco") }, "missing eco")
        assertTrue(problems(pack().copy(eco = "Z99")).any { it.contains("eco") }, "bad letter")
        assertTrue(problems(pack().copy(eco = "C5")).any { it.contains("eco") }, "short code")
        assertEquals(emptyList(), problems(pack().copy(eco = "E99")))
    }

    @Test fun nonOpeningPackDoesNotNeedEco() =
        assertEquals(emptyList(), problems(pack().copy(phase = PackPhase.MIDDLEGAME, eco = null)))

    @Test fun invalidStartFenIsReported() = assertTrue(problems(pack(fen = "not a fen")).any { it.contains("startFen") })

    @Test fun customStartFenIsUsedForLegality() {
        // Endgame-like start: black to move, so first move is the student's.
        val p = pack(side = PackSide.BLACK, fen = "8/8/8/4k3/8/4K3/8/8 b - - 0 1", moves = listOf(student("Kd5")))
        assertEquals(emptyList(), problems(p))
    }

    @Test fun duplicateLineIdsAreReported() {
        val p = pack()
        assertTrue(problems(p.copy(lines = p.lines + p.lines)).any { it.contains("duplicate") })
    }

    @Test fun cardsAreOnePerStudentMoveWithThePositionBefore() {
        val cards = TrainingCards.of(pack())
        assertEquals(listOf("e5", "Nc6"), cards.map { it.answerSan })
        assertTrue(cards[0].fen.startsWith("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq"), cards[0].fen)
        assertEquals(WHY, cards[0].why)
    }

    @Test fun readerRejectsGarbageAndUnknownSchema() {
        assertNull(TrainingPackReader.parse("{"))
        assertNull(TrainingPackReader.parse("""{"schema":9}"""))
    }

    @Test fun openingPackAdaptsToAFichaTheLineTrainerCanRun() {
        val ficha = assertNotNull(pack().toFicha())
        assertNotNull(app.chesstier.academy.openings.LineTrainer.of(ficha, app.chesstier.academy.openings.FichaSide.BLACK))
    }
}

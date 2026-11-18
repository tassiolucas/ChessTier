package app.chesstier.training.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun mv(san: String, why: String? = null, plan: String? = null, reply: String? = null) =
    PackMove(san, why, plan, listOf("tag"), reply)

private fun pack(vararg moves: PackMove, side: PackSide = PackSide.WHITE, introWhy: String = "Ocupar o centro e desenvolver as peças.", fen: String? = null) =
    TrainingPack(
        1, "teste", "Teste", PackPhase.OPENING, 800, 1400, side, eco = "C50",
        intro = PackIntro(introWhy, "Desenvolver e roquear."),
        lines = listOf(PackLine("principal", "Principal", moves.toList(), startFen = fen)),
    )

private fun claims(p: TrainingPack) = PackClaimCheck.problems(p, "teste.json")

class PackClaimCheckTest {
    @Test fun trueClaimsAboutTheMovedPieceAreAccepted() = assertEquals(
        emptyList(), claims(pack(mv("f4", why = "O peão controla e5 e prepara um ataque no flanco do rei."), mv("d5"))),
    )

    @Test fun aPawnThatDoesNotControlTheSquareIsReported() {
        val found = claims(pack(mv("f4", why = "O peão de f4 protege e6 e abre a coluna.")))
        assertEquals(1, found.size)
        assertEquals("teste.json", found[0].file)
        assertEquals("principal", found[0].line)
        assertEquals(1, found[0].ply)
        assertEquals("why", found[0].field)
        assertTrue("e6" in found[0].reason, found[0].reason)
    }

    @Test fun aBlockedRookDoesNotAttackTheFarSquare() {
        val p = pack(mv("a4"), mv("a5"), mv("Ra3", why = "A torre ataca a7 pela coluna a."), mv("Nc6"))
        val found = claims(p)
        assertEquals(listOf(3), found.map { it.ply })
        assertTrue("a7" in found[0].reason)
    }

    @Test fun aRookGuardingItsOwnPawnIsAccepted() =
        assertEquals(emptyList(), claims(pack(mv("a4"), mv("a5"), mv("Ra3", why = "A torre protege o peão de a4 e entra em jogo."), mv("Nc6"))))

    @Test fun attackingAPieceThatIsNotThereIsReported() {
        val found = claims(pack(mv("e4"), mv("e5"), mv("Nf3", why = "O cavalo ataca o bispo de a5 e desenvolve."), mv("Nc6")))
        assertEquals(1, found.size)
        assertTrue("a5" in found[0].reason)
    }

    @Test fun attackingTheRightPieceIsAccepted() =
        assertEquals(emptyList(), claims(pack(mv("e4"), mv("e5"), mv("Nf3", why = "O cavalo ataca o peão de e5 e desenvolve."), mv("Nc6"))))

    @Test fun aPawnWronglyNamedAsDefenderIsReported() {
        val found = claims(pack(mv("e4"), mv("e5"), mv("Nf3", why = "O peão de d6 protege e6 sem motivo."), mv("Nc6")))
        assertEquals(1, found.size)
        assertTrue("d6" in found[0].reason)
    }

    @Test fun severalSquaresAreAllChecked() {
        val ok = claims(pack(mv("e4", why = "O peão controla d5 e f5 no centro.")))
        assertEquals(emptyList(), ok)
        val bad = claims(pack(mv("e4", why = "O peão controla d5 e e5 no centro.")))
        assertEquals(1, bad.size)
        assertTrue("e5" in bad[0].reason)
    }

    @Test fun defendingAnEnemyOccupiedSquareIsReported() {
        val found = claims(pack(mv("e4"), mv("d5"), mv("Nc3", why = "O cavalo defende d5 de forma sólida.")))
        assertEquals(1, found.size)
    }

    @Test fun anyMoveWithATextIsChecked() =
        assertEquals(listOf(2), claims(pack(mv("e4"), mv("e5", why = "O peão ataca a7."))).map { it.ply })

    @Test fun replyClaimsAreCheckedAfterTheOpponentAnswer() {
        val ok = claims(pack(mv("e4", reply = "As Pretas jogam d5 e o peão ataca e4."), mv("d5")))
        assertEquals(emptyList(), ok)
        val bad = claims(pack(mv("e4", reply = "As Pretas jogam d5 e o peão de d5 ataca c3."), mv("d5")))
        assertEquals(1, bad.size)
        assertEquals("reply", bad[0].field)
    }

    @Test fun planClaimsAcceptAnyLaterPosition() =
        assertEquals(emptyList(), claims(pack(mv("e4", plan = "Desenvolver; depois o peão de e4 ataca d5."), mv("d5"))))

    @Test fun everyTextMustStartWithACapital() {
        val found = claims(pack(mv("e4", why = "o peão ocupa o centro.", plan = "desenvolver as peças.", reply = "as Pretas jogam d5."), mv("d5")))
        assertEquals(listOf("why", "plan", "reply"), found.map { it.field })
        assertTrue(found.all { "capital" in it.reason })
    }

    @Test fun introTextMustStartWithACapital() {
        val found = claims(pack(mv("e4"), introWhy = "ocupar o centro."))
        assertEquals(listOf("intro.why"), found.map { it.field })
    }

    @Test fun textsWithoutClaimsAreIgnored() =
        assertEquals(emptyList(), claims(pack(mv("e4", why = "O peão ocupa o centro e abre caminho para o bispo e a dama."), mv("e5"))))
}

class PackClaimCheckConditionalTest {
    @Test fun hypotheticalClausesAreNotCheckedAgainstTheCurrentBoard() = assertEquals(
        emptyList(),
        PackClaimCheck.problems(pack(mv("e4", why = "O peão ocupa o centro: se as Pretas pegarem, o cavalo ataca e5 de volta."), mv("d5")), "t.json"),
    )
}

class PackClaimCheckReplyTest {
    @Test fun aReplyWithoutAPieceNounIsAboutTheMoveThatAnswers() {
        fun found(reply: String) = PackClaimCheck.problems(pack(mv("e4", reply = reply), mv("Nf6"), mv("Nc3")), "t.json")
        assertEquals(emptyList(), found("As Pretas desenvolvem o cavalo com Cf6, atacando e4."))
        assertEquals(1, found("As Pretas desenvolvem o cavalo com Cf6, atacando e5.").size)
    }
}

class PackClaimCheckSideTest {
    private fun found(vararg moves: PackMove) = PackClaimCheck.problems(pack(*moves), "t.json")

    // QA mutation: only the opponent's rook a8 touches a7, so "a torre ataca a7" is false for White.
    @Test fun anUnnamedRookIsNotTheOpponentsRook() {
        val bad = found(mv("e4", why = "A torre ataca a7."), mv("e5"))
        assertEquals(1, bad.size)
        assertEquals("why", bad[0].field)
        assertTrue("a7" in bad[0].reason, bad[0].reason)
    }

    @Test fun anUnnamedRookOfTheMoverSideIsAccepted() =
        assertEquals(emptyList(), found(mv("h4"), mv("e5"), mv("Nf3", why = "O cavalo sai e a torre protege h4."), mv("Nc6")))

    @Test fun planUsesTheSideThatMoved() {
        assertEquals(1, found(mv("e4", plan = "A torre ataca a7."), mv("e5")).size)
    }

    @Test fun replyUsesTheSideThatAnswered() {
        // Black's rook a8 guards a7; White's rook a1 does not.
        assertEquals(emptyList(), found(mv("e4", reply = "As Pretas jogam e5 e a torre protege a7."), mv("e5")))
        assertEquals(1, found(mv("e4", why = "A torre protege a7."), mv("e5")).size)
    }

    @Test fun attackingAFriendlyPieceIsReported() {
        val bad = found(mv("a4"), mv("a5"), mv("Ra3", why = "A torre ataca o peão de a4."), mv("Nc6"))
        assertEquals(1, bad.size)
        assertTrue("not an enemy" in bad[0].reason, bad[0].reason)
        // without naming the piece: the square holds the side's own pawn
        assertEquals(1, found(mv("a4"), mv("a5"), mv("Ra3", why = "A torre ataca a4."), mv("Nc6")).size)
    }
}

class PackClaimCheckRelativeTest {
    @Test fun aRelativeClauseIsAboutWhatQueRefersTo() = assertEquals(
        emptyList(),
        PackClaimCheck.problems(pack(mv("e4", why = "O peão ocupa o centro, uma casa que também protege a7 e a peça que mais ataca h8.")), "t.json"),
    )
}

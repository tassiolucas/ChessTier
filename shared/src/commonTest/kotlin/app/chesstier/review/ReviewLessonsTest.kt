package app.chesstier.review

import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-REV-10: a revisão da partida oferece "Ver lição: <tema>" dos erros e motivos que apareceram no lance mostrado. */
class ReviewLessonsTest {
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private fun moment(
        conceptIds: List<String> = emptyList(), missedIds: List<String> = emptyList(),
        fen: String = start, bestPv: List<String> = emptyList(),
    ) = KeyMoment(
        ply = 9, san = "Qg4", uci = "d1g4", byPlayer = true, fenBefore = fen, bestUci = bestPv.firstOrNull(), quality = "BLUNDER",
        playerWinBefore = 80.0, playerWinAfter = 30.0, conceptIds = conceptIds, missedIds = missedIds, bestPv = bestPv,
    )

    private fun labels(m: KeyMoment) = ReviewLessons.chipsFor(m).map { it.label }

    @Test fun aHangingPieceOfTheMoveOffersTheHangingPieceLesson() {
        val chips = ReviewLessons.chipsFor(moment(conceptIds = listOf("hangs_piece")))
        assertEquals(listOf("Ver lição: Peça pendurada"), chips.map { it.label })
        assertEquals(Destination.AcademyTacticsPlay("theme:hangingPiece"), chips.single().destination)
    }

    @Test fun theSameThemeIsOfferedOnlyOnce() {
        assertEquals(listOf("Ver lição: Peça pendurada"), labels(moment(conceptIds = listOf("hangs_piece"), missedIds = listOf("missed_hanging", "captures_hanging"))))
    }

    @Test fun eachThemeThatAppearedGetsItsOwnButtonInOrder() {
        val chips = ReviewLessons.chipsFor(moment(conceptIds = listOf("fork"), missedIds = listOf("pin")))
        assertEquals(
            listOf(Destination.AcademyTacticsPlay("theme:fork"), Destination.AcademyTacticsPlay("theme:pin")),
            chips.map { it.destination },
        )
    }

    @Test fun aThemeWithoutALessonInTheAcademyOffersNothing() {
        assertEquals(emptyList(), labels(moment(conceptIds = listOf("checkmate", "castles"), missedIds = listOf("nao_existe"))))
        assertEquals(emptyList(), labels(moment()))
    }

    @Test fun theMotifOfTheBestLineAlsoOffersItsLesson() {
        // Cd5-c7+ garfa o rei e8 e a torre a8: o motivo do melhor lance (confirmado na linha do motor) é o garfo.
        val fork = moment(fen = "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", bestPv = listOf("d5c7", "e8d8", "c7a8"))
        assertEquals(listOf(Destination.AcademyTacticsPlay("theme:fork")), ReviewLessons.chipsFor(fork).map { it.destination })
    }
}

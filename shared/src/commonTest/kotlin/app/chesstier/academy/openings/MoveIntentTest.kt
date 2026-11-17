package app.chesstier.academy.openings

import app.chesstier.chess.ChessGame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MoveIntentTest {
    private fun after(vararg sans: String): String {
        val g = ChessGame.fromFen(ChessGame.STARTING_FEN)
        sans.forEach { g.applyMove(g.parseMove(it)!!) }
        return g.fen()
    }

    @Test fun centerPawnOpensTheGame() =
        assertEquals(MoveIntent(IntentKind.CENTER_PAWN, true, "e4"), MoveIntents.of(ChessGame.STARTING_FEN, "e4"))

    @Test fun knightComesOutAsDevelopment() =
        assertEquals(MoveIntent(IntentKind.DEVELOP_KNIGHT, false, "c6"), MoveIntents.of(after("e4", "e5", "Nf3"), "Nc6"))

    @Test fun bishopFromTheBackRankDevelops() =
        assertEquals(IntentKind.DEVELOP_BISHOP, MoveIntents.of(after("e4", "e5", "Nf3", "Nc6"), "Bb5")?.kind)

    @Test fun captureBeatsCenterPawn() =
        assertEquals(IntentKind.CAPTURE, MoveIntents.of(after("e4", "d5"), "exd5")?.kind)

    @Test fun givingCheckmateCountsAsCheck() =
        assertEquals(IntentKind.CHECK, MoveIntents.of(after("f3", "e5", "g4"), "Qh4")?.kind)

    @Test fun capturingWithCheckIsCheck() =
        assertEquals(IntentKind.CHECK, MoveIntents.of(after("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5"), "Bxf7")?.kind)

    @Test fun castlingNamesTheSide() {
        val fen = after("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5")
        assertEquals(MoveIntent(IntentKind.CASTLE_SHORT, true, "g1"), MoveIntents.of(fen, "O-O"))
    }

    @Test fun illegalMoveHasNoIntent() = assertNull(MoveIntents.of(ChessGame.STARTING_FEN, "Nf6"))
}

class VariantViewTest {
    private val ficha = Ficha(
        id = "x", eco = "C00", name = "Francesa", side = FichaSide.BLACK, levelMin = 1, levelMax = 2,
        pgn = "1. e4 e6 2. d4 d5 3. Nc3", why = "", whitePlans = emptyList(), blackPlans = emptyList(), structure = "",
    )

    @Test fun variantDivergesAtTheFirstDifferentPly() {
        val v = assertNotNull(PlayFromHere.variant(ficha, FichaLine("Avanço", "1. e4 e6 2. d4 d5 3. e5", "")))
        assertEquals(5, v.divergesAt)
        assertEquals(listOf("e4", "e6", "d4", "d5", "e5"), v.replay.sans)
        assertEquals(6, v.replay.fens.size)
    }

    @Test fun variantThatExtendsTheMainLineDivergesAfterIt() {
        val v = assertNotNull(PlayFromHere.variant(ficha, FichaLine("Winawer", "1. e4 e6 2. d4 d5 3. Nc3 Bb4", "")))
        assertEquals(6, v.divergesAt)
    }

    @Test fun illegalVariantIsNull() = assertNull(PlayFromHere.variant(ficha, FichaLine("Ruim", "1. e4 e6 2. Nf6", "")))
}

class DialogueTest {
    private val replay = PlayFromHere.replay(
        Ficha("x", "C00", "F", FichaSide.BLACK, 1, 2, "1. e4 e6 2. d4", "", emptyList(), emptyList(), ""),
    )!!

    @Test fun startHasNoConversation() = assertEquals(emptyList(), MoveIntents.dialogue(replay, 0))

    @Test fun firstMoveSpeaksAlone() =
        assertEquals(listOf(IntentKind.CENTER_PAWN), MoveIntents.dialogue(replay, 1).map { it.kind })

    @Test fun replyAnswersTheMoveBefore() {
        val talk = MoveIntents.dialogue(replay, 2)
        assertEquals(listOf(true, false), talk.map { it.white })
        assertEquals(listOf("e4", "e6"), talk.map { it.square })
    }
}

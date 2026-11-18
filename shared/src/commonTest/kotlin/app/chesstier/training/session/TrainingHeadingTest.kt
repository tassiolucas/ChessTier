package app.chesstier.training.session

import kotlin.test.Test
import kotlin.test.assertEquals

class TrainingHeadingTest {
    @Test fun numbersTheMovesAndUsesPortuguesePieceLetters() =
        assertEquals("1.e4 e5 2.Cf3 Cc6 3.Bc4", TrainingHeading.moves("e4 e5 Nf3 Nc6 Bc4 Bc5"))

    @Test fun shortLinesAreKeptWhole() = assertEquals("1.d4 d5", TrainingHeading.moves("d4 d5", plies = 5))
}

package app.chesstier.training.session

import app.chesstier.training.pack.TrainingPackReader
import kotlin.test.Test
import kotlin.test.assertEquals

class TrainingHeadingTest {
    @Test fun numbersTheMovesAndUsesPortuguesePieceLetters() =
        assertEquals("1.e4 e5 2.Cf3 Cc6 3.Bc4", TrainingHeading.moves("e4 e5 Nf3 Nc6 Bc4 Bc5"))

    @Test fun shortLinesAreKeptWhole() = assertEquals("1.d4 d5", TrainingHeading.moves("d4 d5", plies = 5))

    @Test fun levelsShowOneOrARange() {
        assertEquals("N1", TrainingHeading.levels(1, 1))
        assertEquals("N1–N2", TrainingHeading.levels(1, 2))
    }

    @Test fun subtitleIsTheFirstSentenceOfThePlan() {
        val pack = TrainingPackReader.parse(
            """{"schema":1,"id":"x","title":"X","phase":"endgame","eloMin":600,"eloMax":1400,"side":"white",
            "intro":{"why":"Porque sim.","plan":"Conte os lances. Depois empurre o peão."},"lines":[{"id":"a","name":"A","moves":[{"san":"e4","why":"w"}]}]}""",
        )!!
        assertEquals("Conte os lances.", TrainingHeading.subtitle(pack))
    }
}

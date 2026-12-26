package app.chesstier.openings.book

/**
 * The names the book's catalog gives to the position that DEFINES an opening whose pack the title does not find by itself (#467): the pack title
 * ("Defesa Nimzo-Índia") and the catalog ("Defesa Nimzo-Indiana") do not say the same words. One place, by pack id; each name must be the whole
 * name of a catalog position (not a part of a longer one), so a general name never counts for a specific pack:
 * the generic Sicilian is not the Alapin, and the Nimzo-Indian is not its Rubinstein system. The test with the shipped book checks every entry.
 *
 * Packs with no entry are found by their own title, or have no catalog name of their own before the end of their main line, which the book
 * already names (the Dragon and the Sveshnikov, whose catalog lines are the Sicilian's general ones until the defining move; the Evans Gambit,
 * named at 4.b4, the last move of its main line).
 */
object OpeningCatalogNames {
    val exact: Map<String, List<String>> = mapOf(
        "nimzo-india" to listOf("Defesa Nimzo-Indiana"), // 1.d4 Nf6 2.c4 e6 3.Nc3 Bb4
        "nimzo-india-rubinstein" to listOf("Defesa Nimzo-Indiana, Sistema Rubinstein"), // ... 4.e3
        "ataque-indio-rei" to listOf("Ataque Índia do Rei"), // 1.Nf3 d5 2.g3
        "bogo-india" to listOf("Defesa Bogo-Indiana"), // 1.d4 Nf6 2.c4 e6 3.Nf3 Bb4+
        "budapeste" to listOf("Defesa Indiana, Gambito Budapest"), // 1.d4 Nf6 2.c4 e5
        "gambito-danes" to listOf("Gambito Dinamarquês"), // 1.e4 e5 2.d4 exd4 3.c3
        "larsen" to listOf("Ataque Nimzo-Larsen"), // 1.b3
        "benoni-moderna" to listOf("Defesa Benoni, Variante Moderna"), // 1.d4 Nf6 2.c4 c5 3.d5 e6
        "siciliana-alapin" to listOf("Defesa Siciliana, Variante Alapin"), // 1.e4 c5 2.c3
        "siciliana-rossolimo" to listOf("Defesa Siciliana, Ataque Nyezhmetdinov-Rossolimo"), // 1.e4 c5 2.Nf3 Nc6 3.Bb5
    )
}

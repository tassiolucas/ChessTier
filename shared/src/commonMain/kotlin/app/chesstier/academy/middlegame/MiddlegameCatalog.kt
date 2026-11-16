package app.chesstier.academy.middlegame

import app.chesstier.academy.middlegame.MiddlegameSection.Fundamentals
import app.chesstier.academy.middlegame.MiddlegameSection.Imbalances
import app.chesstier.academy.middlegame.MiddlegameSection.PawnStructures
import app.chesstier.academy.middlegame.MiddlegameSection.PlanningCalculation

/**
 * Lessons written by us (ideas and moves, no book text). The pawn-structure lessons use positions of real games (see [GameSource]);
 * the test replays each game to prove it. To grow: add a row here and its strings `academy_middlegame_<id>_*`.
 */
object MiddlegameCatalog {
    val lessons: List<MiddlegameLesson> = listOf(
        MiddlegameLesson("fund-open-file", Fundamentals, "r4rk1/pp3ppp/2n1pn2/8/8/2N1PN2/PP3PPP/3R1RK1 w - - 0 1", 0),
        MiddlegameLesson("fund-outpost", Fundamentals, "r2qr1k1/pp3ppp/2npb3/8/4P3/2N2N2/PP3PPP/R2QR1K1 w - - 0 1", 2, outpost = "d5"),
        MiddlegameLesson("imb-bishop-pair", Imbalances, "r4rk1/pp3ppp/2n1pn2/8/3P4/2B5/PP2BPPP/R4RK1 w - - 0 1", 1),
        MiddlegameLesson("imb-space", Imbalances, "rnbqkbnr/ppp2ppp/4p3/3pP3/3P4/8/PPP2PPP/RNBQKBNR b KQkq - 0 3", 0),
        MiddlegameLesson(
            "struct-iqp", PawnStructures, "r1bq1rk1/pppn1ppp/3bp3/8/2BP1P2/2N2NP1/PP3P1P/R2QK2R w KQ - 1 10", 1,
            PawnStructureTopic.IsolatedQueenPawn,
            source = GameSource(
                white = "Botvinnik, Mikhail", black = "Menchik, Vera", event = "Hastings3435", year = 1934, ply = 18,
                uci = "d2d4 g8f6 c2c4 e7e6 b1c3 d7d5 g1f3 b8d7 c1f4 d5c4 e2e3 f6d5 f1c4 d5f4 e3f4 f8d6 g2g3 e8g8",
            ),
        ),
        MiddlegameLesson(
            "struct-hanging", PawnStructures, "r3k2r/pb1n1ppp/1p1qpn2/8/2PP4/P4N2/1BQ1BPPP/R3K2R b KQkq - 0 13", 0,
            PawnStructureTopic.HangingPawns,
            source = GameSource(
                white = "Levenfish, Grigory", black = "Botvinnik, Mikhail", event = "Moscow/Leningrad m", year = 1937, ply = 25,
                uci = "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 d1c2 d7d5 c4d5 d8d5 e2e3 c7c5 a2a3 b4c3 b2c3 b7b6 g1f3 b8d7 c3c4 d5d6 c1b2 c8b7 f1e2 c5d4 e3d4",
            ),
        ),
        MiddlegameLesson(
            "struct-carlsbad", PawnStructures, "r3brk1/pp2q1pp/2p2n2/3p4/3P4/2N1PR2/PPQN2PP/5RK1 w - - 0 17", 2,
            PawnStructureTopic.Carlsbad,
            source = GameSource(
                white = "Botvinnik, Mikhail", black = "Model, Abram Y", event = "Leningrad-ch", year = 1930, ply = 32,
                uci = "d2d4 g8f6 c2c4 e7e6 b1c3 d7d5 c1g5 f8e7 e2e3 e8g8 g1f3 f6e4 g5e7 d8e7 d1c2 c7c6 f1d3 f7f5 e1g1 b8d7 f3d2 d7f6 d3e4 f5e4 f2f3 e4f3 f1f3 c8d7 a1f1 d7e8 c4d5 e6d5",
            ),
        ),
        MiddlegameLesson(
            "struct-french-chain", PawnStructures, "r1bq1rk1/pp3pbp/1np1p1p1/3pP3/2PP4/1QNBP3/PP1B2PP/R4RK1 b - - 0 12", 1,
            PawnStructureTopic.FrenchChain,
            source = GameSource(
                white = "Botvinnik, Mikhail", black = "Nenarokov, Vladimir Ivanovich", event = "URS-ch05", year = 1927, ply = 23,
                uci = "d2d4 g8f6 c2c4 c7c6 b1c3 d7d5 e2e3 g7g6 g1f3 f8g7 d1b3 e8g8 c1d2 e7e6 f1d3 b8d7 e1g1 d7b6 f3e5 f6d7 f2f4 d7e5 f4e5",
            ),
        ),
        MiddlegameLesson(
            "struct-maroczy", PawnStructures, "r1bq1rk1/pp2ppbp/2np1np1/8/2PNP3/2N1B3/PP2BPPP/R2QK2R w KQ - 0 9", 0,
            PawnStructureTopic.MaroczyBind,
            source = GameSource(
                white = "Botvinnik, Mikhail", black = "Lombardy, William James", event = "Hoogovens", year = 1969, ply = 16,
                uci = "c2c4 c7c5 g1f3 g7g6 e2e4 f8g7 d2d4 c5d4 f3d4 b8c6 c1e3 g8f6 b1c3 e8g8 f1e2 d7d6",
            ),
        ),
        MiddlegameLesson(
            "struct-kings-indian", PawnStructures, "r2qr1k1/pbpn1pbp/1p1p1np1/3Pp3/2P1P3/1P3N2/PBQNBPPP/R3K2R b KQ - 0 11", 1,
            PawnStructureTopic.KingsIndianClosed,
            source = GameSource(
                white = "Duras, Oldrich", black = "Tartakower, Saviely", event = "DSB-19.Kongress", year = 1914, ply = 21,
                uci = "d2d4 g8f6 g1f3 d7d6 b2b3 g7g6 c1b2 f8g7 b1d2 e8g8 e2e3 b8d7 f1e2 b7b6 c2c4 c8b7 d1c2 f8e8 e3e4 e7e5 d4d5",
            ),
        ),
        MiddlegameLesson(
            "struct-hedgehog", PawnStructures, "1rb2rk1/2qnbppp/pp1ppn2/8/2PNP3/1PN2B2/PB1Q1PPP/R4RK1 w - - 0 13", 0,
            PawnStructureTopic.Hedgehog,
            source = GameSource(
                white = "Moller, Jorgen", black = "Tartakower, Saviely", event = "Copenhagen", year = 1923, ply = 24,
                uci = "e2e4 c7c5 g1f3 e7e6 d2d4 c5d4 f3d4 a7a6 f1e2 g8f6 e2f3 d8c7 e1g1 f8e7 b2b3 e8g8 c1b2 d7d6 c2c4 b8d7 b1c3 a8b8 d1d2 b7b6",
            ),
        ),
        MiddlegameLesson(
            "struct-d5-hole", PawnStructures, "2r1rbk1/1p1n1ppp/p2p1n2/q3p3/2P1P3/2N1BP2/PPN1Q1PP/3R1RK1 w - - 0 17", 2,
            PawnStructureTopic.SicilianD5Hole,
            source = GameSource(
                white = "Keres, Paul", black = "Tartakower, Saviely", event = "Ostende", year = 1937, ply = 32,
                uci = "g1f3 g8f6 c2c4 d7d6 b1c3 c8g4 d2d4 b8d7 e2e4 e7e5 f1e2 f8e7 e1g1 e8g8 c1e3 c7c6 f3e1 g4e2 d1e2 f8e8 a1d1 e7f8 f2f3 d8a5 e1c2 a8d8 d4d5 c6d5 c3d5 d8c8 d5c3 a7a6",
            ),
        ),
        MiddlegameLesson(
            "struct-benoni", PawnStructures, "r4r2/1p2qpbk/n2p1npp/p1pP4/2P1PB2/2N2R2/PP1QB1PP/4R1K1 w - - 1 19", 2,
            PawnStructureTopic.Benoni,
            source = GameSource(
                white = "Smyslov, Vassily", black = "Nikolaevsky, Yuri V", event = "URS-ch39", year = 1971, ply = 36,
                uci = "d2d4 g8f6 c2c4 g7g6 b1c3 d7d6 e2e4 f8g7 g1f3 e8g8 f1e2 e7e5 d4d5 a7a5 e1g1 b8a6 d1c2 c8d7 f3e1 c7c5 c1g5 h7h6 g5e3 f6e8 c2d2 g8h7 f2f4 d8e7 e1f3 d7g4 a1e1 e5f4 e3f4 g4f3 f1f3 e8f6",
            ),
        ),
        MiddlegameLesson(
            "struct-stonewall", PawnStructures, "rnb1qrk1/pp2b1pp/2p1pn2/3p1p2/2PP4/2N2NP1/PPQ1PPBP/R1B2RK1 w - - 2 9", 1,
            PawnStructureTopic.Stonewall,
            source = GameSource(
                white = "Rabinovich, Ilya Leontievich", black = "Botvinnik, Mikhail", event = "URS-ch05", year = 1927, ply = 16,
                uci = "d2d4 e7e6 c2c4 f7f5 g2g3 g8f6 f1g2 f8e7 b1c3 e8g8 g1f3 d7d5 e1g1 c7c6 d1c2 d8e8",
            ),
        ),
        MiddlegameLesson("calc-candidates", PlanningCalculation, "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", 1),
        MiddlegameLesson("calc-staged", PlanningCalculation, "r1bq1rk1/pp3ppp/2n1pn2/3p4/3P4/2N1PN2/PP3PPP/R1BQ1RK1 w - - 0 1", 0),
    )

    fun bySection(section: MiddlegameSection): List<MiddlegameLesson> = lessons.filter { it.section == section }
}

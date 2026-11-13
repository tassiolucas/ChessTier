package app.chesstier.training

import app.chesstier.training.LessonPosition.Companion.of as p

/**
 * Exercise positions per lesson (floors 1-2). The side to move is the player. Every lesson of kind Positions has
 * exactly as many positions as its count; tests prove every answer legal and on theme.
 */
object LessonBank {
    private val byLesson: Map<String, List<LessonPosition>> = mapOf(
        // Sarah 1: capture the loose piece with each kind of piece.
        "sarah_1" to listOf(
            p("4k3/8/8/8/p7/8/8/R3K3 w - - 0 1", "a1a4"),
            p("4k3/8/8/8/5p2/8/8/2B1K3 w - - 0 1", "c1f4"),
            p("4k3/8/8/8/8/2p5/8/1N2K3 w - - 0 1", "b1c3"),
            p("4k3/8/8/3p4/8/8/8/3QK3 w - - 0 1", "d1d5"),
            p("4k3/8/8/8/8/8/4n3/4K3 w - - 0 1", "e1e2"),
            p("4k3/8/8/8/3n4/4P3/8/4K3 w - - 0 1", "e3d4"),
        ),
        // Sarah 2: mate in one.
        "sarah_2" to listOf(
            p("6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", "a1a8"),
            p("7k/8/5K2/8/8/8/8/6Q1 w - - 0 1", "g1g7"),
            p("k7/2R5/8/8/8/8/8/7R w - - 0 1", "h1h8"),
            p("6rk/6pp/8/6N1/8/8/8/4K3 w - - 0 1", "g5f7"),
            p("k7/2K5/8/8/8/8/8/1Q6 w - - 0 1", "b1b7", "b1b8", "b1a1", "b1a2"),
            p("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d8"),
            p("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1", "h5f7"),
        ),
        // Sarah 3: the special moves, castling and en passant.
        "sarah_3" to listOf(
            p("4k3/8/8/8/8/8/8/4K2R w K - 0 1", "e1g1"),
            p("r3k3/8/8/8/8/8/8/R3K3 w Qq - 0 1", "e1c1"),
            p("4k2r/8/8/8/8/8/8/4K3 b k - 0 1", "e8g8"),
            p("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1", "e5d6"),
            p("4k3/8/8/8/3pP3/8/8/4K3 b - e3 0 1", "d4e3"),
        ),
        // Sarah 4: promote the pawn.
        "sarah_4" to listOf(
            p("7k/4P3/8/8/8/8/8/4K3 w - - 0 1", "e7e8q"),
            p("4k3/8/8/8/8/8/p7/4K3 b - - 0 1", "a2a1q"),
            p("4k3/8/8/8/8/8/6p1/4K3 b - - 0 1", "g2g1q"),
            p("3k4/5P2/8/8/8/8/8/4K3 w - - 0 1", "f7f8q"),
            p("8/2P1k3/8/8/8/8/8/4K3 w - - 0 1", "c7c8q"),
        ),
        // Raffi 1: take the most valuable piece on offer.
        "raffi_1" to listOf(
            p("4k3/8/8/1p3n2/8/8/8/1Q2K3 w - - 0 1", "b1f5"),
            p("3q2k1/8/8/8/p2R4/8/8/4K3 w - - 0 1", "d4d8"),
            p("6k1/r7/8/8/3B4/8/1p6/4K3 w - - 0 1", "d4a7"),
            p("4k3/8/2q5/5r2/3N4/8/8/4K3 w - - 0 1", "d4c6"),
            p("3q2k1/8/8/8/p7/8/8/3QK3 w - - 0 1", "d1d8"),
            p("6k1/8/8/3n1p2/4P3/8/8/4K3 w - - 0 1", "e4d5"),
        ),
        // Raffi 2: trade a cheaper piece for a more valuable one.
        "raffi_2" to listOf(
            p("4k3/8/2p5/3n4/4P3/8/8/4K3 w - - 0 1", "e4d5"),
            p("4k3/8/8/8/2r5/8/1N6/4K3 w - - 0 1", "b2c4"),
            p("4k3/8/5r2/8/8/8/1B6/4K3 w - - 0 1", "b2f6"),
            p("4k3/8/8/8/8/8/8/R2q2K1 w - - 0 1", "a1d1"),
            p("4k3/8/8/8/8/3p4/4B3/4K3 b - - 0 1", "d3e2"),
            p("4k3/8/8/8/8/2n5/8/3QK3 b - - 0 1", "c3d1"),
            p("4k3/8/8/8/8/6r1/5B2/4K3 w - - 0 1", "f2g3"),
            p("4k3/8/8/8/8/8/q7/R3K3 w - - 0 1", "a1a2"),
        ),
        // Raffi 3: take the piece nobody defends.
        "raffi_3" to listOf(
            p("4k3/8/8/8/8/8/n7/R3K3 w - - 0 1", "a1a2"),
            p("4k3/8/8/8/3b4/8/8/3RK3 w - - 0 1", "d1d4"),
            p("4k3/8/8/3n4/8/2N5/8/4K3 w - - 0 1", "c3d5"),
            p("r3k3/8/8/8/8/8/8/4K2Q w - - 0 1", "h1a8"),
            p("3rk3/8/8/8/3B4/8/8/6K1 b - - 0 1", "d8d4"),
            p("4k3/8/8/q7/8/8/8/R3K3 w - - 0 1", "a1a5"),
            p("4k3/8/8/8/4b3/3P4/8/4K3 w - - 0 1", "d3e4"),
        ),
        // Raffi 4: capture with check.
        "raffi_4" to listOf(
            p("r3k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1a8"),
            p("4k3/8/8/7p/8/8/8/4K2Q w - - 0 1", "h1h5"),
            p("4k3/8/8/1p6/8/8/8/4KB2 w - - 0 1", "f1b5"),
            p("7k/5p2/8/4N3/8/8/8/4K3 w - - 0 1", "e5f7"),
            p("8/4k3/3p4/4P3/8/8/8/4K3 w - - 0 1", "e5d6"),
            p("3rk3/8/8/8/8/8/8/3QK3 b - - 0 1", "d8d1"),
        ),
    )

    /** Null for lessons without exercise positions (the proof game, or opponents without content). */
    fun positionsFor(lesson: Lesson): List<LessonPosition>? = byLesson[lesson.id]
}

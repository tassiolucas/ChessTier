package app.chesstier.academy.endgames

/**
 * Syzygy verdicts for the catalog start positions, captured on 2026-11-15 from the public Lichess tablebase
 * (tools/endgame-verdicts.sh regenerates them). The catalog test compares them with each lesson's declared goal,
 * so the expected result is not written by the same hand as the position.
 * Key: lesson id. Value: FEN and category for the side to move.
 */
val endgameVerdictFixture: Map<String, Pair<String, String>> = mapOf(
    "kqk" to ("8/8/8/4k3/8/8/8/3QK3 w - - 0 1" to "win"),
    "krk" to ("8/8/8/4k3/8/8/8/R3K3 w - - 0 1" to "win"),
    "k2rk" to ("8/8/8/3k4/8/8/R7/R3K3 w - - 0 1" to "win"),
    "square" to ("8/8/6k1/8/1P6/8/8/7K w - - 0 1" to "win"),
    "opposition" to ("4k3/8/4K3/4P3/8/8/8/8 w - - 0 1" to "win"),
    "keysquares" to ("8/3k4/8/4K3/4P3/8/8/8 w - - 0 1" to "win"),
    "lucena" to ("1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1" to "win"),
    "philidor" to ("4k3/8/r7/4P3/4K3/8/8/7R b - - 0 1" to "draw"),
    "wrongbishop" to ("7k/8/5K2/7P/8/8/B7/8 b - - 0 1" to "draw"),
    "queenvspawn" to ("8/8/8/8/8/1k6/2p5/K1Q5 w - - 0 1" to "win"),
)

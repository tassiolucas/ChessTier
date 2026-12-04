package app.chesstier.lessons

import app.chesstier.insight.Concept
import app.chesstier.journey.Roster

/** Difficulty dots of a stop in the design: 1 easy, 2 medium, 3 hard. */
enum class LessonLevel { EASY, MEDIUM, HARD }

/**
 * Puzzle subjects of floors 1-5. [lichess] are the tags of the floor pack a stop draws from, never empty: a theme without
 * positions opens nothing, it does not draw "any puzzle" (AC-AUL-37). [concept] is only the name shown for the theme.
 * Floor 1 tags (`pieceLines`, `loosePiece`...) are curated rows of floor-01-built.tsv, checked by chess rules in the tests.
 */
enum class LessonTheme(val concept: Concept?, val lichess: Set<String>) {
    PIECE_LINES(null, setOf("pieceLines")),
    KNIGHT_MOVES(null, setOf("knightMoves")),
    LOOSE_PIECE(Concept.CAPTURES_HANGING, setOf("loosePiece")),
    PROTECT_PIECE(null, setOf("protectPiece")),
    ESCAPE_CHECK(null, setOf("escapeCheck")),
    MATE_IN_ONE(Concept.CHECKMATE, setOf("queenMate")),
    BACK_RANK_MATE(Concept.CHECKMATE, setOf("backRankMate1")),
    PROMOTION(null, setOf("promote")),
    FORK(null, setOf("fork")),
    PIN(null, setOf("pin")),
    SKEWER(null, setOf("skewer")),
    WEAK_F7(null, setOf("attackingF2F7")),
    MATE_IN_TWO(null, setOf("mateIn2")),
    LADDER_MATE(null, setOf("ladderMate")),
    EN_PASSANT(null, setOf("enPassant")),
    BACK_RANK_MATE_IN_TWO(null, setOf("backRankMate")),
    // Floor 6 (Vitor)
    SACRIFICE(null, setOf("sacrifice")),
    CAPTURING_DEFENDER(null, setOf("capturingDefender")),
    EXPOSED_KING(null, setOf("exposedKing")),
    QUEENSIDE_ATTACK(null, setOf("queensideAttack")),
    ROOK_ENDGAME(null, setOf("rookEndgame")),
    DEFENSIVE_MOVE(null, setOf("defensiveMove")),
    PILLSBURY_CORNER_MATE(null, setOf("pillsburysMate", "cornerMate")),
    KINGSIDE_ATTACK(null, setOf("kingsideAttack")),
    // Floor 7 (Kamila)
    QUIET_MOVE(null, setOf("quietMove")),
    LONG(null, setOf("long")),
    ZUGZWANG(null, setOf("zugzwang")),
    VUKOVIC_SWALLOWSTAIL_MATE(null, setOf("vukovicMate", "swallowstailMate")),
    // Floor 8 (Laura)
    UNDER_PROMOTION(null, setOf("underPromotion")),
    DISCOVERED_CHECK(null, setOf("discoveredCheck")),
    VERY_LONG(null, setOf("veryLong")),
    INTERMEZZO(null, setOf("intermezzo")),
    QUEEN_ENDGAME(null, setOf("queenEndgame")),
    ADVANCED_PAWN(null, setOf("advancedPawn")),
    TRAPPED_PIECE(null, setOf("trappedPiece")),

    // Floors 9-12: Lichess themes of the shipped packs (floor-09..12.tsv).
    MATE_IN_FIVE(null, setOf("mateIn5")),
    MATE_IN_FOUR(null, setOf("mateIn4")),
    CRUSHING(null, setOf("crushing")),
    BISHOP_KNIGHT_MATE(null, setOf("bishopKnightMate")),
    QUEEN_ROOK_ENDGAME(null, setOf("queenRookEndgame")),
    MASTER(null, setOf("master")),
    MASTER_VS_MASTER(null, setOf("masterVsMaster")),
    XRAY(null, setOf("xRayAttack")),
    INTERFERENCE(null, setOf("interference")),
    COLLINEAR(null, setOf("collinearMove")),
    BISHOP_ENDGAME(null, setOf("bishopEndgame")),
    SUPER_GM(null, setOf("superGM")),
    PAWN_ENDGAME(null, setOf("pawnEndgame")),
    KNIGHT_ENDGAME(null, setOf("knightEndgame")),
    DEFLECTION(null, setOf("deflection")),
    /** Floor 12 top of the bank: the band has few rows per theme, so the hardest stop draws from all of them. */
    HARDEST(null, setOf("zugzwang", "rookEndgame", "deflection", "quietMove", "interference")),
    INTERFERENCE_AND_DEFLECTION(null, setOf("interference", "deflection")),
    // Floor 3 (Carol)
    DISCOVERED_ATTACK(null, setOf("discoveredAttack")),
    DOUBLE_CHECK(null, setOf("doubleCheck")),
    SMOTHERED_MATE(null, setOf("smotheredMate")),
    ANASTASIA_ARABIAN_MATE(null, setOf("anastasiaMate", "arabianMate")),
    OPENING_TRAPS(null, setOf("opening")),
    // Floor 4 (Roberto)
    ATTRACTION(null, setOf("attraction")),
    OVERLOADED_PIECE(null, setOf("overloadedPiece")),
    // Curated from rows of the floor pack by chess rules (PackCuratorTool derives these tags): Lichess has no such theme.
    DESPERADO(null, setOf("desperado")),
    ANSWER_WITH_CHECK(null, setOf("answerCheck")),
    ROOK_PAWN_SEVENTH(null, setOf("rookPawnSeventh")),
    HOOK_BODEN_MATE(null, setOf("hookMate", "bodenMate")),
    OPPOSITION(null, setOf("opposition")),
    KEY_SQUARES(null, setOf("keySquares")),
    MATE_IN_THREE(null, setOf("mateIn3")),
    // Floor 5 (Lygia)
    X_RAY(null, setOf("xRayAttack")),
    CLEARANCE(null, setOf("clearance")),
    // Built king-and-pawn positions proved by an exact solver (floor-04-built.tsv, floor-05-built.tsv): the bank has none inside the band.
    DISTANT_OPPOSITION(null, setOf("distantOpposition")),
    MORPHY_OPERA_MATE(null, setOf("morphysMate", "operaMate")),
    DOUBLE_BISHOP_MATE(null, setOf("doubleBishopMate")),
}

sealed interface LessonFormat {
    /** [positions] puzzles of [theme]; the stop is done when all are solved. */
    data class Puzzles(val theme: LessonTheme, val positions: Int) : LessonFormat

    /** Short game from a middlegame [startFen], player ahead. */
    data class ShortGame(val startFen: String) : LessonFormat

    /** Full game from the initial position. */
    data object FullGame : LessonFormat
}

/** One door of the street. [number] is 1-based and is also the fixed order. */
data class Lesson(val number: Int, val name: String, val level: LessonLevel, val kind: LessonFormat)

/** A neighbourhood trail: fixed ordered [lessons] and the [tutorName] that opens after all of them. */
class TutorLessons(val tutorId: String, val theme: String, val tutorName: String, val lessons: List<Lesson>) {
    init {
        require(lessons.isEmpty() || lessons.size == STOPS) { "a tutor has no lessons yet or $STOPS, got ${lessons.size}" }
        require(lessons.map { it.number } == (1..lessons.size).toList()) { "lessons must be numbered from 1 in order" }
    }

    /** Copy of this trail whose game stop [number] starts from [fen] (debug shortcut `lesson-match/<N>?fen=`; the real trail is untouched). */
    fun withStartFen(number: Int, fen: String) =
        TutorLessons(tutorId, theme, tutorName, lessons.map { if (it.number == number) it.copy(kind = LessonFormat.ShortGame(fen)) else it })

    companion object {
        const val STOPS = 15

        private fun puzzles(n: Int, name: String, level: LessonLevel, theme: LessonTheme, positions: Int) =
            Lesson(n, name, level, LessonFormat.Puzzles(theme, positions))

        private fun short(n: Int, name: String, level: LessonLevel, fen: String) = Lesson(n, name, level, LessonFormat.ShortGame(fen))
        private fun full(n: Int, name: String, level: LessonLevel) = Lesson(n, name, level, LessonFormat.FullGame)

        /** Sarah (floor 1): titles, kinds and themes of the curriculum; the built positions are plain rule/mate setups. */
        val SARAH: TutorLessons = TutorLessons(
            "sarah", "Rua dos Gatos", "Sarah",
            listOf(
                puzzles(1, "Como andam torre, bispo e dama", LessonLevel.EASY, LessonTheme.PIECE_LINES, 12),
                puzzles(2, "Como andam cavalo, rei e peão", LessonLevel.EASY, LessonTheme.KNIGHT_MOVES, 15),
                puzzles(3, "Pegue a peça sem defesa", LessonLevel.EASY, LessonTheme.LOOSE_PIECE, 10),
                puzzles(4, "Proteja sua peça", LessonLevel.EASY, LessonTheme.PROTECT_PIECE, 12),
                puzzles(5, "Saia do xeque", LessonLevel.EASY, LessonTheme.ESCAPE_CHECK, 15),
                puzzles(6, "Mate em 1 com a dama", LessonLevel.MEDIUM, LessonTheme.MATE_IN_ONE, 12),
                puzzles(7, "Mate na última fileira", LessonLevel.MEDIUM, LessonTheme.BACK_RANK_MATE, 14),
                puzzles(8, "O peão vira dama", LessonLevel.MEDIUM, LessonTheme.PROMOTION, 13),
                // Piece values: player a knight up in a quiet middlegame, so the good trade is on the board.
                short(9, "Quanto vale cada peça", LessonLevel.MEDIUM, "r2q1rk1/ppp2ppp/2n1b3/3p4/3P4/2N1PN2/PP3PPP/R1BQ1RK1 w - - 0 9"),
                // Both kings still in the centre and castling rights intact: castle, then play on.
                short(10, "Roque: o rei em segurança", LessonLevel.MEDIUM, "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 6 5"),
                // Queen up against a lone king: win without stalemating.
                short(11, "Cuidado com o afogado", LessonLevel.HARD, "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1"),
                // Queen and king against king, kings far apart: the "box" method.
                short(12, "Mate com dama e rei", LessonLevel.HARD, "8/8/8/8/3k4/8/8/K6Q w - - 0 1"),
                full(13, "Abrir o jogo: centro e peças para fora", LessonLevel.HARD),
                full(14, "Caça às peças soltas", LessonLevel.HARD),
                full(15, "Termine com mate", LessonLevel.HARD),
            ),
        )

        /**
         * Raffi (floor 2, Elo 400–800): titles, kinds and Lichess themes of the curriculum. Puzzles come from floor-02.tsv
         * plus the built floor-02-built.tsv (ladder mate, en passant); the short-game positions are plain legal setups.
         */
        val RAFFI: TutorLessons = TutorLessons(
            "raffi", "Praia dos Mil Passos", "Raffi",
            listOf(
                puzzles(1, "O garfo do cavalo", LessonLevel.EASY, LessonTheme.FORK, 10),
                puzzles(2, "A cravada", LessonLevel.EASY, LessonTheme.PIN, 10),
                puzzles(3, "O espeto", LessonLevel.EASY, LessonTheme.SKEWER, 10),
                puzzles(4, "O ponto fraco f7", LessonLevel.EASY, LessonTheme.WEAK_F7, 10),
                puzzles(5, "Mate em 2", LessonLevel.EASY, LessonTheme.MATE_IN_TWO, 10),
                puzzles(6, "Mate da escadinha", LessonLevel.MEDIUM, LessonTheme.LADDER_MATE, 6),
                puzzles(7, "Captura en passant", LessonLevel.MEDIUM, LessonTheme.EN_PASSANT, 6),
                puzzles(8, "Mate do corredor em 2", LessonLevel.MEDIUM, LessonTheme.BACK_RANK_MATE_IN_TWO, 10),
                // Rook and king against king, kings apart: cut the ranks.
                short(9, "Mate com torre e rei", LessonLevel.MEDIUM, "8/8/8/8/4k3/8/8/R3K3 w - - 0 1"),
                // Pawn race: the black king is too far from the b-pawn, count the square.
                short(10, "O peão corre: regra do quadrado", LessonLevel.MEDIUM, "8/8/7k/8/1P6/8/8/K7 w - - 0 1"),
                // Quiet middlegame with queens on: look for the double attack.
                short(11, "Ataque duplo com a dama", LessonLevel.HARD, "r3k2r/ppp2ppp/2n1bn2/3q4/3P4/2N1BN2/PPP1QPPP/R3K2R w KQkq - 0 1"),
                // A piece up (knight): trade down and simplify.
                short(12, "Com vantagem, troque peças", LessonLevel.HARD, "r2q1rk1/ppp2ppp/4b3/3p4/3Pn3/2N1PN2/PPPQBPPP/R3K2R w KQ - 0 1"),
                full(13, "Abertura Italiana", LessonLevel.HARD),
                full(14, "Não caia no mate do pastor", LessonLevel.HARD),
                full(15, "Jogo do peão da dama", LessonLevel.HARD),
            ),
        )

        private fun floor(
            id: String, place: String, name: String, puzzleStops: List<Triple<String, LessonTheme, Int>>,
            shorts: List<Pair<String, String>>, fulls: List<String>,
        ): TutorLessons {
            fun level(n: Int) = when { n <= 5 -> LessonLevel.EASY; n <= 10 -> LessonLevel.MEDIUM; else -> LessonLevel.HARD }
            val all = puzzleStops.mapIndexed { i, (title, theme, count) -> puzzles(i + 1, title, level(i + 1), theme, count) } +
                shorts.mapIndexed { i, (title, fen) -> short(9 + i, title, level(9 + i), fen) } +
                fulls.mapIndexed { i, title -> full(13 + i, title, level(13 + i)) }
            return TutorLessons(id, place, name, all)
        }

        /**
         * Vitor (floor 6, Elo 1400–1600): curriculum titles; puzzles from floor-06.tsv. Stop 8 draws `mateIn4` (the pack widens its length filter
         * to veryLong for it). Short games are plain legal setups.
         */
        val VITOR: TutorLessons = floor(
            "vitor", "Mirante das Nuvens", "Vitor",
            listOf(
                Triple("Sacrifício grego", LessonTheme.SACRIFICE, 10),
                Triple("Mine a defesa", LessonTheme.CAPTURING_DEFENDER, 10),
                Triple("Sacrifique para abrir o rei", LessonTheme.EXPOSED_KING, 10),
                Triple("Ataque no roque grande", LessonTheme.QUEENSIDE_ATTACK, 10),
                Triple("Construir a ponte (Lucena)", LessonTheme.ROOK_ENDGAME, 10),
                Triple("Defesa Philidor de torre", LessonTheme.DEFENSIVE_MOVE, 10),
                Triple("Mate de Pillsbury e mate do canto", LessonTheme.PILLSBURY_CORNER_MATE, 10),
                Triple("Mate em 4", LessonTheme.MATE_IN_FOUR, 10),
            ),
            listOf(
                // Knight already on d5 with no black pawn able to kick it.
                "O cavalo no posto avançado" to "r1bq1rk1/pp2bppp/2np1n2/3N4/4P3/2N1B3/PPP1BPPP/R2Q1RK1 w - - 0 1",
                // Kings on opposite wings: whoever opens the enemy king first wins the race.
                "Roques opostos: corrida de ataques" to "r4rk1/pp2bppp/2n1pn2/q2p4/3P4/P1NBBN2/1PQ2PPP/2KR3R w - - 0 1",
                // Lucena position: rook and pawn on the 7th against rook; build the bridge.
                "Ganhe a Lucena" to "3K4/3P1k2/8/8/8/8/r7/4R3 w - - 0 1",
                // Open position with pawns on both wings: bishop against knight.
                "Cavalo contra bispo" to "8/5pk1/6p1/3n4/8/2B3P1/5P1P/6K1 w - - 0 1",
            ),
            listOf("Defesa Siciliana", "Abertura Inglesa", "Ataque ao rei de verdade"),
        )

        /**
         * Kamila (floor 7, Elo 1600–1800): puzzles from floor-07.tsv. Every stop draws the theme of its title: Lichess has no `desperado`,
         * so stop 3 (the desperate piece) draws `sacrifice`; stop 6 (triangulation) draws `pawnEndgame`; stop 8 draws the `long` tag.
         */
        val KAMILA: TutorLessons = floor(
            "kamila", "Jardim Escondido", "Kamila",
            listOf(
                Triple("O lance quieto", LessonTheme.QUIET_MOVE, 10),
                Triple("Zugzwang", LessonTheme.ZUGZWANG, 10),
                Triple("A peça desesperada", LessonTheme.DESPERADO, 10),
                Triple("Responda com xeque", LessonTheme.ANSWER_WITH_CHECK, 10),
                Triple("Lance de defesa preciso", LessonTheme.DEFENSIVE_MOVE, 10),
                Triple("Triangulação", LessonTheme.PAWN_ENDGAME, 10),
                Triple("Mate de Vukovic e mate da cauda de andorinha", LessonTheme.VUKOVIC_SWALLOWSTAIL_MATE, 10),
                Triple("Combinação longa", LessonTheme.LONG, 10),
            ),
            listOf(
                // Pawn chain e5/d4 against c5/d5: hit the base.
                "Ataque à base da cadeia" to "r1bqk2r/pp2bppp/2n1pn2/2ppP3/3P1B2/2P2N2/PP1N1PPP/R2QKB1R w KQkq - 0 1",
                // Carlsbad structure (white has no c-pawn): the minority attack b4-b5.
                "Ataque de minoria" to "r1bq1rk1/pp2bppp/2p1pn2/3p4/3P4/2NBPN2/PPQ2PPP/R1B2RK1 w - - 0 1",
                // Opposite-coloured bishops with an extra pawn: know when it is a draw.
                "Bispos de cores opostas" to "8/4bkp1/p7/1p2p2p/1P2P3/P2B1P2/6PP/6K1 w - - 0 1",
                // Active rook against a passive one.
                "Final de torre ativo" to "2r5/5pk1/6p1/p6p/P6P/6P1/5PK1/3R4 w - - 0 1",
            ),
            listOf("Defesa Índia do Rei", "Gambito da Dama com ataque de minoria", "Jogue com profilaxia"),
        )

        /** Laura (floor 8, Elo 1800–2000): puzzles from floor-08.tsv; the repertoire games (13-15) are the player's choice. */
        val LAURA: TutorLessons = floor(
            "laura", "Salão da Praça Vermelha", "Laura",
            listOf(
                Triple("Promova para cavalo", LessonTheme.UNDER_PROMOTION, 10),
                Triple("Xeque descoberto", LessonTheme.DISCOVERED_CHECK, 10),
                Triple("Combinação muito longa", LessonTheme.VERY_LONG, 10),
                Triple("Ataque e defesa no mesmo lance", LessonTheme.INTERMEZZO, 10),
                Triple("Peão de torre na 7ª", LessonTheme.ROOK_PAWN_SEVENTH, 9),
                Triple("Final de dama", LessonTheme.QUEEN_ENDGAME, 10),
                Triple("Rompimento de peões", LessonTheme.ADVANCED_PAWN, 10),
                Triple("Peça presa no meio de jogo", LessonTheme.TRAPPED_PIECE, 10),
            ),
            listOf(
                // White's isolated d-pawn: use e5/c5 and attack.
                "Jogar com o peão isolado" to "r1bq1rk1/pp2bppp/2n1pn2/8/2BP4/2N2N2/PP3PPP/R1BQ1RK1 w - - 0 1",
                // Black's isolated d-pawn: blockade on d4, trade pieces, attack it.
                "Jogar contra o peão isolado" to "r1bq1rk1/pp2bppp/2n2n2/3p4/8/2N1PN2/PP2BPPP/R1BQ1RK1 w - - 0 1",
                // Queen ending, a pawn up.
                "Final de dama e peão" to "8/6k1/3q2p1/8/5P2/6P1/6K1/4Q3 w - - 0 1",
                // Rook ending with pawns on both wings.
                "Torre e peões dos dois lados" to "3r4/pp3pk1/2p3p1/7p/P4P1P/1P4P1/2R3K1/8 w - - 0 1",
            ),
            listOf("Meu repertório de brancas", "Meu repertório contra 1.e4", "Meu repertório contra 1.d4"),
        )

        
        /** Thiele (floor 9, Elo 2000–2200): long calculation and theoretical endings. Bishop+knight mates are built (floor-09-built.tsv); the short-game positions are plain legal setups. */
        val THIELE: TutorLessons = TutorLessons(
            "thiele", "Parque do Latido", "Thiele",
            listOf(
                puzzles(1, "Mate em 5 ou mais", LessonLevel.EASY, LessonTheme.MATE_IN_FIVE, 8),
                puzzles(2, "Mate em 4 com sacrifício", LessonLevel.EASY, LessonTheme.MATE_IN_FOUR, 8),
                puzzles(3, "Do bom para o esmagador", LessonLevel.EASY, LessonTheme.CRUSHING, 8),
                puzzles(4, "O lance quieto no ataque", LessonLevel.EASY, LessonTheme.QUIET_MOVE, 8),
                puzzles(5, "Mate com bispo e cavalo", LessonLevel.EASY, LessonTheme.BISHOP_KNIGHT_MATE, 6),
                puzzles(6, "Dama contra torre", LessonLevel.MEDIUM, LessonTheme.QUEEN_ROOK_ENDGAME, 8),
                puzzles(7, "Torre contra bispo ou cavalo", LessonLevel.MEDIUM, LessonTheme.ROOK_ENDGAME, 8),
                puzzles(8, "Ataque com peças de mestres", LessonLevel.MEDIUM, LessonTheme.MASTER, 8),
                // Rook ending: attack one weakness, then open a second.
                short(9, "Dois pontos fracos", LessonLevel.MEDIUM, "2r5/p1p2kp1/5p1p/8/P4P2/5KP1/7P/2R5 w - - 0 1"),
                // Knight in front of the passed pawn (Nimzowitsch).
                short(10, "Bloqueie o peão passado", LessonLevel.MEDIUM, "8/5kp1/5p1p/8/3p4/2N2P2/5KPP/8 w - - 0 1"),
                // Quiet middlegame: rook for a minor piece to own the squares.
                short(11, "Sacrifício de qualidade", LessonLevel.HARD, "r1bq1rk1/pp2bppp/2n1pn2/3p4/3P4/4PN2/PP1NBPPP/2RQ1RK1 w - - 0 1"),
                // Queen against rook: win against the tutor's defence.
                short(12, "Dama contra torre na prática", LessonLevel.HARD, "8/8/8/8/3k4/8/r7/2Q1K3 w - - 0 1"),
                full(13, "Estrutura Maroczy", LessonLevel.HARD),
                full(14, "Estrutura Benoni e Índia do Rei", LessonLevel.HARD),
                full(15, "Partida de cálculo", LessonLevel.HARD),
            ),
        )

        /** Igor (floor 10, Elo 2200–2400): master strategy and defence. Short-game positions are plain legal setups. */
        val IGOR: TutorLessons = TutorLessons(
            "igor", "Floresta das Lendas", "Igor",
            listOf(
                puzzles(1, "Salve a partida", LessonLevel.EASY, LessonTheme.DEFENSIVE_MOVE, 8),
                puzzles(2, "Só um lance salva", LessonLevel.EASY, LessonTheme.DEFENSIVE_MOVE, 8),
                puzzles(3, "Mestre contra mestre", LessonLevel.EASY, LessonTheme.MASTER_VS_MASTER, 8),
                puzzles(4, "Ataque em raio X avançado", LessonLevel.EASY, LessonTheme.XRAY, 8),
                puzzles(5, "Interferência que decide", LessonLevel.EASY, LessonTheme.INTERFERENCE, 8),
                puzzles(6, "Movimento colinear", LessonLevel.MEDIUM, LessonTheme.COLLINEAR, 8),
                puzzles(7, "Rei ativo no final", LessonLevel.MEDIUM, LessonTheme.PAWN_ENDGAME, 8),
                puzzles(8, "Fortaleza simples", LessonLevel.MEDIUM, LessonTheme.BISHOP_ENDGAME, 8),
                // Minor pieces against pawns.
                short(9, "Peças contra peões", LessonLevel.MEDIUM, "8/5pk1/6p1/3B4/p1p5/P1P2K2/1P6/4N3 w - - 0 1"),
                // Lasting domination for a pawn or the exchange.
                short(10, "Sacrifício posicional", LessonLevel.MEDIUM, "r2q1rk1/pp2bppp/4bn2/4p3/3nP3/2N1BN1P/PPP1QPP1/3R1RK1 w - - 0 1"),
                // Rook ending a pawn down: active rook.
                short(11, "Final de torre prático", LessonLevel.HARD, "8/5pk1/6p1/p6p/P4P2/1r4P1/6K1/3R4 w - - 0 1"),
                // A pawn down: resist and draw.
                short(12, "Defenda a posição pior", LessonLevel.HARD, "r1bq1rk1/pp2bppp/2n1pn2/2pp4/3P1B2/2P1PN2/1P1NBPPP/R2QK2R w KQ - 0 1"),
                full(13, "Prepare a abertura", LessonLevel.HARD),
                full(14, "Iniciativa a qualquer custo", LessonLevel.HARD),
                full(15, "Partida estratégica longa", LessonLevel.HARD),
            ),
        )

        /** Raphael (floor 11, Elo 2400–2800): Dvoretsky endings and elite puzzles. Super GM rows are scarce in the band (13), hence 5 per stop. */
        val RAPHAEL: TutorLessons = TutorLessons(
            "raphael", "Oficina Eletrizante", "Raphael",
            listOf(
                puzzles(1, "Puzzles de Super GM", LessonLevel.EASY, LessonTheme.SUPER_GM, 5),
                puzzles(2, "Casas correspondentes", LessonLevel.EASY, LessonTheme.PAWN_ENDGAME, 8),
                puzzles(3, "Tempos de reserva", LessonLevel.EASY, LessonTheme.PAWN_ENDGAME, 8),
                puzzles(4, "Refúgio do afogado", LessonLevel.EASY, LessonTheme.DEFENSIVE_MOVE, 8),
                puzzles(5, "Cavalo sozinho contra peões", LessonLevel.EASY, LessonTheme.KNIGHT_ENDGAME, 8),
                puzzles(6, "Combinação de Super GM longa", LessonLevel.MEDIUM, LessonTheme.SUPER_GM, 5),
                puzzles(7, "Defesa em posição de elite", LessonLevel.MEDIUM, LessonTheme.DEFENSIVE_MOVE, 8),
                puzzles(8, "Zugzwang no meio de jogo", LessonLevel.MEDIUM, LessonTheme.ZUGZWANG, 8),
                // Same-coloured bishops: when does it win.
                short(9, "Bispos de mesma cor", LessonLevel.MEDIUM, "2b5/5k2/4p1p1/1p2P1P1/1P2B3/8/5K2/8 w - - 0 1"),
                // Material down but no way in.
                short(10, "Construa uma fortaleza", LessonLevel.MEDIUM, "8/8/8/8/3b4/7p/5k2/7K w - - 0 1"),
                // Pawn down for the initiative: play to the end.
                short(11, "Compensação pelo material", LessonLevel.HARD, "r1bq1rk1/ppp1bppp/2n1pn2/3p4/3P4/2N1PN2/PP3PPP/R1BQ1RK1 w - - 0 1"),
                // Queen ending: active king and passed pawn against checks.
                short(12, "Final de dama prático", LessonLevel.HARD, "8/5pk1/6p1/1q5p/P4P2/6P1/6K1/3Q4 w - - 0 1"),
                full(13, "Preparação contra a tutora", LessonLevel.HARD),
                full(14, "Posição fechada de manobra", LessonLevel.HARD),
                full(15, "Posição aberta e aguda", LessonLevel.HARD),
            ),
        )

        /** Fabiano (floor 12, Elo 2800–3000): elite synthesis. The band has few rows per theme, so stops draw 4–5 positions; mateIn5, underPromotion and superGM widen to 2500–3500 (OVERRIDES in build_floors.py). */
        val FABIANO: TutorLessons = TutorLessons(
            "fabiano", "Fortaleza do Estrategista", "Fabiano",
            listOf(
                puzzles(1, "O puzzle mais difícil", LessonLevel.EASY, LessonTheme.HARDEST, 5),
                puzzles(2, "Mate longo de elite", LessonLevel.EASY, LessonTheme.MATE_IN_FIVE, 5),
                puzzles(3, "Zugzwang de elite", LessonLevel.EASY, LessonTheme.ZUGZWANG, 5),
                puzzles(4, "Defesa impossível", LessonLevel.EASY, LessonTheme.DEFENSIVE_MOVE, 5),
                puzzles(5, "Subpromoção difícil", LessonLevel.EASY, LessonTheme.UNDER_PROMOTION, 4),
                puzzles(6, "Interferência e desvio juntos", LessonLevel.MEDIUM, LessonTheme.INTERFERENCE_AND_DEFLECTION, 5),
                puzzles(7, "Final de torre de elite", LessonLevel.MEDIUM, LessonTheme.ROOK_ENDGAME, 5),
                puzzles(8, "Lance quieto decisivo", LessonLevel.MEDIUM, LessonTheme.QUIET_MOVE, 5),
                // Pure technique with a minimal edge.
                short(9, "Converta a vantagem mínima", LessonLevel.MEDIUM, "8/5pk1/4p1p1/3pP2p/P2P1P1P/6P1/5K2/8 w - - 0 1"),
                // Trade one advantage for another.
                short(10, "Troque uma vantagem por outra", LessonLevel.MEDIUM, "r2q1rk1/pp2bpp1/4bn2/4p3/3nP3/2N1BN1P/PPP1QPP1/3R1RK1 w - - 0 1"),
                // Fortress or stalemate against the tutor.
                short(11, "Salve o final perdido", LessonLevel.HARD, "8/8/8/3k4/8/1p6/1K6/8 w - - 0 1"),
                // Sacrifices in sequence towards mate.
                short(12, "Ataque sem volta", LessonLevel.HARD, "r1bq1rk1/pppnbppp/4p3/3pP3/3P4/2NB1N2/PPP2PPP/R1BQ1RK1 w - - 0 1"),
                full(13, "Repertório completo de brancas", LessonLevel.HARD),
                full(14, "Repertório completo de pretas", LessonLevel.HARD),
                full(15, "O ensaio do desafio", LessonLevel.HARD),
            ),
        )
        /**
         * Carol (floor 3, Elo 800–1000): titles, kinds and Lichess themes of the curriculum. Puzzles come from floor-03.tsv plus the
         * built floor-03-built.tsv (exposed king: the bank has none in the band); short-game positions are plain legal setups.
         */
        val CAROL: TutorLessons = TutorLessons(
            "carol", "Laboratório das Cores", "Carol",
            listOf(
                puzzles(1, "Ataque descoberto", LessonLevel.EASY, LessonTheme.DISCOVERED_ATTACK, 10),
                puzzles(2, "Xeque duplo", LessonLevel.EASY, LessonTheme.DOUBLE_CHECK, 10),
                puzzles(3, "Tire o defensor", LessonLevel.EASY, LessonTheme.CAPTURING_DEFENDER, 10),
                // Only 9 trapped pieces inside the band pass the chess rule (no safe square, won by the line), hence 9.
                puzzles(4, "Peça presa", LessonLevel.EASY, LessonTheme.TRAPPED_PIECE, 9),
                // Only 7 smothered mates sit inside the band, hence 6.
                puzzles(5, "Mate sufocado", LessonLevel.EASY, LessonTheme.SMOTHERED_MATE, 6),
                puzzles(6, "Mate de Anastasia e mate árabe", LessonLevel.MEDIUM, LessonTheme.ANASTASIA_ARABIAN_MATE, 10),
                puzzles(7, "Rei exposto", LessonLevel.MEDIUM, LessonTheme.EXPOSED_KING, 8),
                puzzles(8, "Armadilhas da abertura", LessonLevel.MEDIUM, LessonTheme.OPENING_TRAPS, 10),
                // King and pawn against king: the king walks in front of the pawn.
                short(9, "Rei e peão contra rei", LessonLevel.MEDIUM, "4k3/8/4K3/4P3/8/8/8/8 w - - 0 1"),
                // Forced mate in 3 (Lichess puzzle 034yb, CC0, proved by search in LessonThemeCoverageTest): Qf6, then Rh1 and Rh8#.
                short(10, "Mate em 3", LessonLevel.MEDIUM, "3r1r1k/p1p2p1P/4p1p1/4P3/7Q/P3nK2/q5P1/nR6 w - - 0 27"),
                // Every white piece still at home: develop first, attack later.
                short(11, "Desenvolva antes de atacar", LessonLevel.HARD, "r1bqkb1r/pppp1ppp/2n2n2/4p3/4P3/3P1N2/PPP2PPP/RNBQKB1R w KQkq - 0 4"),
                // A bishop up for a pawn: no hurry, trade and win.
                short(12, "Converta a peça a mais", LessonLevel.HARD, "r2q1rk1/pp3ppp/2n2n2/3p4/3P4/2N1PN2/PPQ2PPP/R1B1K2R w KQ - 0 1"),
                full(13, "Abertura Escocesa", LessonLevel.HARD),
                full(14, "Defesa Escandinava", LessonLevel.HARD),
                full(15, "Defesa Philidor", LessonLevel.HARD),
            ),
        )

        /** Roberto (floor 4, Elo 1000–1200): puzzles come from floor-04.tsv; short-game positions are plain legal setups. */
        val ROBERTO: TutorLessons = TutorLessons(
            "roberto", "Ginásio do Último Round", "Roberto",
            listOf(
                puzzles(1, "Desvie o defensor", LessonLevel.EASY, LessonTheme.DEFLECTION, 10),
                puzzles(2, "Atraia o rei para a armadilha", LessonLevel.EASY, LessonTheme.ATTRACTION, 10),
                puzzles(3, "Peça sobrecarregada", LessonLevel.EASY, LessonTheme.OVERLOADED_PIECE, 9),
                puzzles(4, "Mate do gancho e mate de Boden", LessonLevel.EASY, LessonTheme.HOOK_BODEN_MATE, 10),
                puzzles(5, "Oposição", LessonLevel.EASY, LessonTheme.OPPOSITION, 10),
                puzzles(6, "Casas-chave", LessonLevel.MEDIUM, LessonTheme.KEY_SQUARES, 10),
                puzzles(7, "Ataque ao rei que rocou pequeno", LessonLevel.MEDIUM, LessonTheme.KINGSIDE_ATTACK, 10),
                puzzles(8, "Mate em 3", LessonLevel.MEDIUM, LessonTheme.MATE_IN_THREE, 10),
                // The d-file is open for both: take it and invade.
                short(9, "Torre na coluna aberta", LessonLevel.MEDIUM, "r2r2k1/pp3ppp/2n2n2/8/8/2N1BN2/PP3PPP/R2R2K1 w - - 0 1"),
                // Rook to the seventh rank, where the pawns are.
                short(10, "Torre na sétima fileira", LessonLevel.MEDIUM, "r5k1/pp3ppp/8/8/8/8/PP3PPP/3R2K1 w - - 0 1"),
                // King and pawn against king: use the opposition to promote.
                short(11, "Ganhe o final de peões", LessonLevel.HARD, "8/3k4/8/8/1P1K4/8/8/8 w - - 0 1"),
                // Queen against a lone knight: separate and capture.
                short(12, "Dama contra peça menor", LessonLevel.HARD, "8/8/4k3/8/6n1/8/3Q4/4K3 w - - 0 1"),
                full(13, "Defesa Francesa", LessonLevel.HARD),
                full(14, "Defesa Caro-Kann", LessonLevel.HARD),
                full(15, "Ganhe a coluna e invada", LessonLevel.HARD),
            ),
        )

        /** Lygia (floor 5, Elo 1200–1400): puzzles come from floor-05.tsv; short-game positions are plain legal setups. */
        val LYGIA: TutorLessons = TutorLessons(
            "lygia", "Estádio da Colina", "Lygia",
            listOf(
                puzzles(1, "O lance intermediário", LessonLevel.EASY, LessonTheme.INTERMEZZO, 10),
                puzzles(2, "Ataque em raio X", LessonLevel.EASY, LessonTheme.X_RAY, 10),
                puzzles(3, "Abra caminho", LessonLevel.EASY, LessonTheme.CLEARANCE, 10),
                puzzles(4, "Corte a defesa", LessonLevel.EASY, LessonTheme.INTERFERENCE, 10),
                puzzles(5, "Peão passado que decide", LessonLevel.EASY, LessonTheme.ADVANCED_PAWN, 10),
                puzzles(6, "Oposição a distância", LessonLevel.MEDIUM, LessonTheme.DISTANT_OPPOSITION, 10),
                puzzles(7, "Mate de Morphy e mate da Ópera", LessonLevel.MEDIUM, LessonTheme.MORPHY_OPERA_MATE, 10),
                puzzles(8, "Mate de dois bispos", LessonLevel.MEDIUM, LessonTheme.DOUBLE_BISHOP_MATE, 10),
                // Black has an isolated d-pawn: block it and surround it.
                short(9, "Peão isolado: ataque e bloqueie", LessonLevel.MEDIUM, "r1bq1rk1/pp2bppp/2n2n2/3p4/8/2N1BN2/PP2BPPP/R2Q1RK1 w - - 0 1"),
                // Bishop against bishop with pawns on the colour of the bad one.
                short(10, "Bispo bom, bispo ruim", LessonLevel.MEDIUM, "8/1p3k2/p1p1p3/2P1P3/P2P4/1B3K2/8/5b2 w - - 0 1"),
                // The a-pawn is far from the kings: use it to pull the king away.
                short(11, "Peão passado de fora", LessonLevel.HARD, "8/5pk1/6p1/4K3/8/8/P4PP1/8 w - - 0 1"),
                // Can the knight hold the two pawns alone?
                short(12, "Cavalo ou bispo contra peões", LessonLevel.HARD, "8/6pp/4k3/8/8/4N3/6PP/6K1 w - - 0 1"),
                full(13, "Gambito da Dama Recusado", LessonLevel.HARD),
                full(14, "Ruy Lopez (Espanhola)", LessonLevel.HARD),
                full(15, "Partida com plano", LessonLevel.HARD),
            ),
        )

        private val withLessons = listOf(SARAH, RAFFI, CAROL, ROBERTO, LYGIA, VITOR, KAMILA, LAURA, THIELE, IGOR, RAPHAEL, FABIANO).associateBy { it.tutorId }

        /** Every tutor of the elevator; only the ones in [withLessons] have lessons so far. */
        val all: List<TutorLessons> = Roster.all.map { tutor ->
            withLessons[tutor.id] ?: TutorLessons(tutor.id, "", tutor.name, emptyList())
        }

        /** The tutor of [floor] (AC-AUL-39): who names and shows up on the journey screens outside the lesson; the Sarah when the floor is unknown. */
        fun forFloor(floor: Int): TutorLessons = Roster.forFloor(floor)?.let { floorTutor -> all.firstOrNull { it.tutorId == floorTutor.id } } ?: SARAH
    }
}

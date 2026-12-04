package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.replayMoves
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonLevel
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Floors 3–5 (Carol, Roberto, Lygia; #291 #292 #293): composition, titles, themes and that every stop can be filled from the shipped packs. */
class Floors345LessonsTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"

    private class Floor(
        val n: Int, val trail: TutorLessons, val place: String, val titles: List<String>, val themes: List<String>,
        val counts: List<Int>, val extraPacks: List<String> = emptyList(),
    )

    private val floors = listOf(
        Floor(
            3, TutorLessons.CAROL, "Laboratório das Cores",
            listOf(
                "Ataque descoberto", "Xeque duplo", "Tire o defensor", "Peça presa", "Mate sufocado", "Mate de Anastasia e mate árabe",
                "Rei exposto", "Armadilhas da abertura", "Rei e peão contra rei", "Mate em 3", "Desenvolva antes de atacar",
                "Converta a peça a mais", "Abertura Escocesa", "Defesa Escandinava", "Defesa Philidor",
            ),
            listOf("DISCOVERED_ATTACK", "DOUBLE_CHECK", "CAPTURING_DEFENDER", "TRAPPED_PIECE", "SMOTHERED_MATE", "ANASTASIA_ARABIAN_MATE", "EXPOSED_KING", "OPENING_TRAPS"),
            listOf(10, 10, 10, 9, 6, 10, 8, 10), listOf("floor-03-built.tsv"),
        ),
        Floor(
            4, TutorLessons.ROBERTO, "Ginásio do Último Round",
            listOf(
                "Desvie o defensor", "Atraia o rei para a armadilha", "Peça sobrecarregada", "Mate do gancho e mate de Boden", "Oposição",
                "Casas-chave", "Ataque ao rei que rocou pequeno", "Mate em 3", "Torre na coluna aberta", "Torre na sétima fileira",
                "Ganhe o final de peões", "Dama contra peça menor", "Defesa Francesa", "Defesa Caro-Kann", "Ganhe a coluna e invada",
            ),
            listOf("DEFLECTION", "ATTRACTION", "OVERLOADED_PIECE", "HOOK_BODEN_MATE", "OPPOSITION", "KEY_SQUARES", "KINGSIDE_ATTACK", "MATE_IN_THREE"),
            listOf(10, 10, 9, 10, 10, 10, 10, 10), listOf("floor-04-built.tsv"),
        ),
        Floor(
            5, TutorLessons.LYGIA, "Estádio da Colina",
            listOf(
                "O lance intermediário", "Ataque em raio X", "Abra caminho", "Corte a defesa", "Peão passado que decide", "Oposição a distância",
                "Mate de Morphy e mate da Ópera", "Mate de dois bispos", "Peão isolado: ataque e bloqueie", "Bispo bom, bispo ruim",
                "Peão passado de fora", "Cavalo ou bispo contra peões", "Gambito da Dama Recusado", "Ruy Lopez (Espanhola)", "Partida com plano",
            ),
            listOf("INTERMEZZO", "X_RAY", "CLEARANCE", "INTERFERENCE", "ADVANCED_PAWN", "DISTANT_OPPOSITION", "MORPHY_OPERA_MATE", "DOUBLE_BISHOP_MATE"),
            List(8) { 10 }, listOf("floor-05-built.tsv"),
        ),
    )

    private fun load(name: String) = requireNotNull(LessonPack.parse(File(dir + name).readText())) { "$name invalid" }

    @Test fun everyFloorIsItsTutorOnThePlaceWithFifteenStops() {
        for (f in floors) {
            val tutor = Roster.forFloor(f.n)!!
            assertEquals(tutor.id, f.trail.tutorId, "floor ${f.n}")
            assertEquals(f.place, f.trail.theme)
            assertEquals((1..15).toList(), f.trail.lessons.map { it.number })
        }
    }

    @Test fun compositionIsEightPuzzlesFourShortGamesThreeFullGames() {
        for (f in floors) {
            val k = f.trail.lessons.map { it.kind }
            assertEquals((1..8).toList(), f.trail.lessons.filter { it.kind is LessonFormat.Puzzles }.map { it.number }, "floor ${f.n}")
            assertEquals(listOf(9, 10, 11, 12), f.trail.lessons.filter { it.kind is LessonFormat.ShortGame }.map { it.number })
            assertEquals(listOf(13, 14, 15), f.trail.lessons.filter { it.kind is LessonFormat.FullGame }.map { it.number })
            assertEquals(15, k.size)
            assertEquals(List(5) { LessonLevel.EASY } + List(5) { LessonLevel.MEDIUM } + List(5) { LessonLevel.HARD }, f.trail.lessons.map { it.level })
        }
    }

    @Test fun titlesThemesAndSizesFollowTheCurriculum() {
        for (f in floors) {
            assertEquals(f.titles, f.trail.lessons.map { it.name }, "floor ${f.n} titles")
            val puzzles = f.trail.lessons.map { it.kind }.filterIsInstance<LessonFormat.Puzzles>()
            assertEquals(f.themes, puzzles.map { it.theme.name }, "floor ${f.n} themes")
            assertEquals(f.counts, puzzles.map { it.positions }, "floor ${f.n} sizes")
        }
    }

    @Test fun everyPuzzleStopIsFilledWithPositionsInsideTheEloBand() {
        for (f in floors) {
            val tutor = Roster.forFloor(f.n)!!
            val band = tutor.eloMin..tutor.eloMax
            val positions = (listOf("floor-%02d.tsv".format(f.n)) + f.extraPacks).flatMap { load(it).positions }
            for (stop in f.trail.lessons.filter { it.kind is LessonFormat.Puzzles }) {
                val k = stop.kind as LessonFormat.Puzzles
                assertTrue(k.theme.lichess.isNotEmpty(), "${stop.name} has no Lichess theme")
                val picked = positions.filter { it.rating in band && it.themes.any(k.theme.lichess::contains) }
                assertTrue(picked.size >= k.positions, "floor ${f.n} ${stop.name}: ${picked.size} positions for ${k.positions}")
            }
        }
    }

    @Test fun builtExposedKingPositionsReallyMateInsideTheBand() {
        val built = load("floor-03-built.tsv").positions
        assertTrue(built.size >= 8 && built.all { "exposedKing" in it.themes })
        for (p in built) {
            assertTrue(p.rating in 800..1000, "${p.id} outside the band")
            assertTrue(requireNotNull(replayMoves(p.solution, p.fen)) { p.id }.game.isCheckmate(), "${p.id} is not mate")
        }
    }

    @Test fun gameStopsStartFromLegalPositionsWithWhiteToMoveAndAGame() {
        for (f in floors) {
            for (stop in f.trail.lessons.filter { it.kind is LessonFormat.ShortGame }) {
                val fen = (stop.kind as LessonFormat.ShortGame).startFen
                val game = assertNotNull(runCatching { ChessGame.fromFen(fen) }.getOrNull(), "${stop.name}: $fen")
                assertEquals("w", fen.split(' ')[1], "${stop.name}: player must move first")
                assertTrue(game.legalMoves().isNotEmpty() && !game.isCheckmate() && !game.isStalemate(), "${stop.name}: no game to play")
            }
        }
    }

    @Test fun convertingStopsStartWithTheMaterialEdge() {
        val values = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9)
        fun edge(fen: String) = fen.substringBefore(' ').sumOf { c -> (values[c.lowercaseChar()] ?: 0) * if (c.isUpperCase()) 1 else -1 }
        val convert = TutorLessons.CAROL.lessons[11].kind as LessonFormat.ShortGame
        assertTrue(edge(convert.startFen) >= 3, "Converta a peça a mais starts with edge ${edge(convert.startFen)}")
        val queenVsMinor = TutorLessons.ROBERTO.lessons[11].kind as LessonFormat.ShortGame
        assertTrue(edge(queenVsMinor.startFen) >= 5, "Dama contra peça menor starts with edge ${edge(queenVsMinor.startFen)}")
    }

    @Test fun kingAndPawnStopsHaveOnlyKingsAndPawns() {
        val k = TutorLessons.CAROL.lessons[8].kind as LessonFormat.ShortGame
        val pieces = k.startFen.substringBefore(' ').filter { it.isLetter() }.lowercase().toList().sorted().joinToString("")
        assertEquals("kkp", pieces)
        val pawnEnding = TutorLessons.ROBERTO.lessons[10].kind as LessonFormat.ShortGame
        assertTrue(pawnEnding.startFen.substringBefore(' ').filter { it.isLetter() }.lowercase().all { it in "kp" })
    }
}

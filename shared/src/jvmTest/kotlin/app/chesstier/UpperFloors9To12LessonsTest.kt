package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.replayMoves
import app.chesstier.engine.opponentFor
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.journey.TutorAccess
import app.chesstier.journey.TutorExam
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Floors 9-12 (#297-#300): Thiele, Igor, Raphael, Fabiano. Same shape as floor 2: 15 stops (8/4/3), release by the previous exam, positions inside the Elo band. */
class UpperFloors9To12LessonsTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"
    private val trails = mapOf(9 to TutorLessons.THIELE, 10 to TutorLessons.IGOR, 11 to TutorLessons.RAPHAEL, 12 to TutorLessons.FABIANO)

    private fun load(name: String) = requireNotNull(LessonPack.parse(File(dir + name).readText())) { "$name invalid" }
    private fun positions(floor: Int): List<app.chesstier.puzzle.LessonPosition> {
        val tag = floor.toString().padStart(2, '0')
        val built = File(dir + "floor-$tag-built.tsv").takeIf { it.exists() }?.let { load(it.name).positions }.orEmpty()
        return load("floor-$tag.tsv").positions + built
    }

    private val expectedTitles = mapOf(
        9 to listOf(
            "Mate em 5 ou mais", "Mate em 4 com sacrifício", "Do bom para o esmagador", "O lance quieto no ataque", "Mate com bispo e cavalo",
            "Dama contra torre", "Torre contra bispo ou cavalo", "Ataque com peças de mestres", "Dois pontos fracos", "Bloqueie o peão passado",
            "Sacrifício de qualidade", "Dama contra torre na prática", "Estrutura Maroczy", "Estrutura Benoni e Índia do Rei", "Partida de cálculo",
        ),
        10 to listOf(
            "Salve a partida", "Só um lance salva", "Mestre contra mestre", "Ataque em raio X avançado", "Interferência que decide", "Movimento colinear",
            "Rei ativo no final", "Fortaleza simples", "Peças contra peões", "Sacrifício posicional", "Final de torre prático", "Defenda a posição pior",
            "Prepare a abertura", "Iniciativa a qualquer custo", "Partida estratégica longa",
        ),
        11 to listOf(
            "Puzzles de Super GM", "Casas correspondentes", "Tempos de reserva", "Refúgio do afogado", "Cavalo sozinho contra peões",
            "Combinação de Super GM longa", "Defesa em posição de elite", "Zugzwang no meio de jogo", "Bispos de mesma cor", "Construa uma fortaleza",
            "Compensação pelo material", "Final de dama prático", "Preparação contra a tutora", "Posição fechada de manobra", "Posição aberta e aguda",
        ),
        12 to listOf(
            "O puzzle mais difícil", "Mate longo de elite", "Zugzwang de elite", "Defesa impossível", "Subpromoção difícil", "Interferência e desvio juntos",
            "Final de torre de elite", "Lance quieto decisivo", "Converta a vantagem mínima", "Troque uma vantagem por outra", "Salve o final perdido",
            "Ataque sem volta", "Repertório completo de brancas", "Repertório completo de pretas", "O ensaio da prova",
        ),
    )

    @Test fun eachUpperFloorHasItsTutorAndFifteenStopsInTheEightFourThreeMix() {
        for ((floor, trail) in trails) {
            val tutor = Roster.forFloor(floor)!!
            assertEquals(tutor.id, trail.tutorId, "floor $floor")
            assertEquals((1..15).toList(), trail.lessons.map { it.number }, "floor $floor")
            assertEquals(8, trail.lessons.count { it.kind is LessonFormat.Puzzles }, "floor $floor puzzles")
            assertEquals(listOf(9, 10, 11, 12), trail.lessons.filter { it.kind is LessonFormat.ShortGame }.map { it.number }, "floor $floor short")
            assertEquals(listOf(13, 14, 15), trail.lessons.filter { it.kind is LessonFormat.FullGame }.map { it.number }, "floor $floor full")
        }
    }

    @Test fun titlesFollowTheCurriculum() {
        for ((floor, trail) in trails) assertEquals(expectedTitles.getValue(floor), trail.lessons.map { it.name }, "floor $floor")
    }

    @Test fun everyPuzzleStopIsFilledInsideTheEloBand() {
        for ((floor, trail) in trails) {
            val tutor = Roster.forFloor(floor)!!
            // Floor 12 widens mateIn5/underPromotion to 2500-3500 (OVERRIDES in build_floors.py, #289): too few rows in 2800-3000.
            val band = if (floor == 12) 2500..3500 else tutor.eloMin..tutor.eloMax
            val all = positions(floor)
            for (stop in trail.lessons.filter { it.kind is LessonFormat.Puzzles }) {
                val k = stop.kind as LessonFormat.Puzzles
                assertTrue(k.theme.lichess.isNotEmpty(), "floor $floor ${stop.name}: no Lichess theme")
                val picked = all.filter { it.rating in band && it.themes.any(k.theme.lichess::contains) }
                assertTrue(picked.size >= k.positions, "floor $floor ${stop.name}: ${picked.size} positions for ${k.positions}")
            }
        }
    }

    @Test fun bishopAndKnightMatesAreBuiltAndReallyMate() {
        val built = load("floor-09-built.tsv").positions.filter { "bishopKnightMate" in it.themes }
        assertTrue(built.size >= 6, "only ${built.size} built bishop+knight mates")
        for (p in built) {
            val g = requireNotNull(replayMoves(p.solution, p.fen)) { p.id }.game
            assertTrue(g.isCheckmate(), "${p.id} is not mate")
            assertEquals(2, ChessGame.fromFen(p.fen).placement.count { it in "BNbn" }, "${p.id}: needs exactly bishop and knight")
        }
    }

    @Test fun gameStopsStartFromLegalPositionsAndAreNotFinished() {
        for ((floor, trail) in trails) {
            for (stop in trail.lessons.map { it.kind }.filterIsInstance<LessonFormat.ShortGame>()) {
                val g = assertNotNull(runCatching { ChessGame.fromFen(stop.startFen) }.getOrNull(), "floor $floor ${stop.startFen}")
                assertTrue(g.legalMoves().isNotEmpty(), "floor $floor ${stop.startFen}")
            }
        }
    }

    @Test fun examStrengthIsTheCalibratedStockfishOfTheBand() {
        for (floor in 9..12) {
            val t = Roster.forFloor(floor)!!
            assertEquals(t.eloMax, t.challengeEngineElo)
            val spec = opponentFor(t.challengeEngineElo)
            assertEquals(0.0, spec.randomMoveRate, "floor $floor never blunders on purpose")
        }
    }

    @Test fun eachFloorOpensOnlyAfterThePreviousExamIsWon() {
        for (floor in 9..12) {
            val tutor = Roster.forFloor(floor)!!
            val previous = Roster.forFloor(floor - 1)!!
            val locked = JourneyProgress(List(floor - 2) { FloorProgress.Won } + FloorProgress.Unlocked + List(Roster.FLOORS - floor + 1) { FloorProgress.Locked })
            assertFalse(TutorAccess.canEnter(locked, tutor.id), "floor $floor open too early")
            val done = LessonsProgress().with(previous.id, LessonProgress(completed = 15))
            val won = assertNotNull(TutorExam.finish(locked, done, previous.id, 1.0, previous.eloMax), "floor $floor")
            assertTrue(TutorAccess.canEnter(won.journey, tutor.id), "floor $floor closed after exam win")
        }
    }
}

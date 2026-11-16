package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.engine.opponentFor
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.journey.TutorAccess
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Floors 6-8 (Vitor 1400–1600, Kamila 1600–1800, Laura 1800–2000): composition, curriculum titles/themes, packs, gate, exam strength. */
class UpperFloorsLessonsTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"

    private class Floor(val n: Int, val trail: TutorLessons, val id: String, val place: String, val titles: List<String>, val themes: List<String>)

    private val floors = listOf(
        Floor(
            6, TutorLessons.VITOR, "vitor", "Mirante das Nuvens",
            listOf(
                "Sacrifício grego", "Mine a defesa", "Sacrifique para abrir o rei", "Ataque no roque grande", "Construir a ponte (Lucena)",
                "Defesa Philidor de torre", "Mate de Pillsbury e mate do canto", "Mate em 4", "O cavalo no posto avançado",
                "Roques opostos: corrida de ataques", "Ganhe a Lucena", "Cavalo contra bispo", "Defesa Siciliana", "Abertura Inglesa", "Ataque ao rei de verdade",
            ),
            listOf("SACRIFICE", "CAPTURING_DEFENDER", "EXPOSED_KING", "QUEENSIDE_ATTACK", "ROOK_ENDGAME", "DEFENSIVE_MOVE", "PILLSBURY_CORNER_MATE", "KINGSIDE_ATTACK"),
        ),
        Floor(
            7, TutorLessons.KAMILA, "kamila", "Jardim Escondido",
            listOf(
                "O lance quieto", "Zugzwang", "A peça desesperada", "Responda com xeque", "Lance de defesa preciso", "Triangulação",
                "Mate de Vukovic e mate da cauda de andorinha", "Combinação longa", "Ataque à base da cadeia", "Ataque de minoria",
                "Bispos de cores opostas", "Final de torre ativo", "Defesa Índia do Rei", "Gambito da Dama com ataque de minoria", "Jogue com profilaxia",
            ),
            listOf("QUIET_MOVE", "ZUGZWANG", "ROOK_ENDGAME", "DEFENSIVE_MOVE", "DEFENSIVE_MOVE", "ZUGZWANG", "VUKOVIC_SWALLOWSTAIL_MATE", "QUIET_MOVE"),
        ),
        Floor(
            8, TutorLessons.LAURA, "laura", "Salão da Praça Vermelha",
            listOf(
                "Promova para cavalo", "Xeque descoberto", "Combinação muito longa", "Ataque e defesa no mesmo lance", "Peão de torre na 7ª", "Final de dama",
                "Rompimento de peões", "Peça presa no meio de jogo", "Jogar com o peão isolado", "Jogar contra o peão isolado", "Final de dama e peão",
                "Torre e peões dos dois lados", "Meu repertório de brancas", "Meu repertório contra 1.e4", "Meu repertório contra 1.d4",
            ),
            listOf("UNDER_PROMOTION", "DISCOVERED_CHECK", "VERY_LONG", "INTERMEZZO", "ROOK_ENDGAME", "QUEEN_ENDGAME", "ADVANCED_PAWN", "TRAPPED_PIECE"),
        ),
    )

    private fun pack(f: Floor) = requireNotNull(LessonPack.parse(File(dir + "floor-%02d.tsv".format(f.n)).readText())) { "floor ${f.n} pack invalid" }

    @Test fun eachFloorHasFifteenStopsComposedEightFourThree() {
        for (f in floors) {
            val t = f.trail
            assertEquals(f.id, t.tutorId); assertEquals(f.place, t.theme)
            assertEquals((1..15).toList(), t.lessons.map { it.number }, "floor ${f.n}")
            assertEquals((1..8).toList(), t.lessons.filter { it.kind is LessonFormat.Puzzles }.map { it.number })
            assertEquals((9..12).toList(), t.lessons.filter { it.kind is LessonFormat.ShortGame }.map { it.number })
            assertEquals((13..15).toList(), t.lessons.filter { it.kind is LessonFormat.FullGame }.map { it.number })
        }
    }

    @Test fun titlesAndPuzzleThemesFollowTheCurriculum() {
        for (f in floors) {
            assertEquals(f.titles, f.trail.lessons.map { it.name }, "titles floor ${f.n}")
            assertEquals(f.themes, f.trail.lessons.filter { it.kind is LessonFormat.Puzzles }.map { (it.kind as LessonFormat.Puzzles).theme.name }, "themes floor ${f.n}")
        }
    }

    @Test fun everyPuzzleStopIsFilledInsideTheEloBand() {
        for (f in floors) {
            val opp = Roster.forFloor(f.n)!!
            val band = opp.eloMin..opp.eloMax
            val all = pack(f).positions
            for (stop in f.trail.lessons.filter { it.kind is LessonFormat.Puzzles }) {
                val k = stop.kind as LessonFormat.Puzzles
                assertTrue(k.theme.lichess.isNotEmpty(), "${stop.name}: no Lichess theme")
                val picked = all.filter { it.rating in band && it.themes.any(k.theme.lichess::contains) }
                assertTrue(picked.size >= k.positions, "floor ${f.n} ${stop.name}: ${picked.size} positions for ${k.positions}")
            }
        }
    }

    @Test fun gameStopsStartFromLegalPositionsWithMaterialToPlay() {
        for (f in floors) for (stop in f.trail.lessons.filter { it.kind is LessonFormat.ShortGame }) {
            val fen = (stop.kind as LessonFormat.ShortGame).startFen
            val game = assertNotNull(runCatching { ChessGame.fromFen(fen) }.getOrNull(), "${stop.name}: $fen")
            assertTrue(game.hasMatingMaterial(true) && !game.isStalemate() && game.legalMoves().isNotEmpty(), "${stop.name}: $fen")
        }
    }

    @Test fun floorsStayLockedUntilThePreviousFloorIsWonAndThenOpen() {
        for (f in floors) {
            fun journey(current: FloorProgress) = JourneyProgress(List(f.n - 1) { FloorProgress.Won } + current + List(12 - f.n) { FloorProgress.Locked })
            assertTrue(!TutorAccess.canEnter(journey(FloorProgress.Locked), f.id), "floor ${f.n} open while locked")
            assertTrue(TutorAccess.canEnter(journey(FloorProgress.Unlocked), f.id), "floor ${f.n} closed while released")
        }
    }

    @Test fun examEngineStrengthIsInsideTheFloorBand() {
        for (f in floors) {
            val opp = Roster.forFloor(f.n)!!
            val spec = opponentFor(opp.challengeEngineElo)
            assertTrue(spec.elo in opp.eloMin..opp.eloMax, "floor ${f.n}: engine Elo ${spec.elo} outside ${opp.eloMin}-${opp.eloMax}")
            assertEquals(0.0, spec.randomMoveRate)
        }
    }
}

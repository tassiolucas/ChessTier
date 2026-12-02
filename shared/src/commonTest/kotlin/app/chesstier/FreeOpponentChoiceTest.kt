package app.chesstier

import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeLevel
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.FreeOpponent
import app.chesstier.game.freeOpponentElo
import app.chesstier.game.freeOpponentKind
import app.chesstier.game.freeOpponentSpec
import app.chesstier.game.freeTutorElo
import app.chesstier.game.presentedTutorIds
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-JOG-13 (#790, fase 2): adversário do Jogo livre (motor ou tutor apresentado) e dificuldade Fácil/Médio/Difícil. */
class FreeOpponentChoiceTest {
    /** AC-JOG-13 critério 3: contra o motor, Médio é o Elo do jogador, Fácil/Difícil ±100 (o que os três botões faziam). */
    @Test fun engineFollowsThePlayersEloByDifficulty() {
        assertEquals(640, freeOpponentElo(FreeOpponent.Engine, EngineKind.STOCKFISH, 640, FreeLevel.SAME))
        assertEquals(540, freeOpponentElo(FreeOpponent.Engine, EngineKind.STOCKFISH, 640, FreeLevel.EASIER))
        assertEquals(740, freeOpponentElo(FreeOpponent.Engine, EngineKind.STOCKFISH, 640, FreeLevel.HARDER))
    }

    /** AC-JOG-13 critério 3: com tutor, o Elo parte do Elo fixo do tutor e não depende do Elo do jogador. */
    @Test fun tutorHasAFixedEloThePlayersEloDoesNotMove() {
        val carol = FreeOpponent.Tutor("carol")
        val fixed = freeTutorElo("carol")
        assertEquals(900, fixed) // faixa 800–1000 da Carol
        for (player in listOf(0, 640, 2000)) {
            assertEquals(fixed, freeOpponentElo(carol, EngineKind.STOCKFISH, player, FreeLevel.SAME))
            assertEquals(fixed - 100, freeOpponentElo(carol, EngineKind.STOCKFISH, player, FreeLevel.EASIER))
            assertEquals(fixed + 100, freeOpponentElo(carol, EngineKind.STOCKFISH, player, FreeLevel.HARDER))
        }
    }

    @Test fun everyTutorHasAFixedEloInsideItsBand() {
        for (t in Roster.all) assertEquals((t.eloMin + t.eloMax) / 2, freeTutorElo(t.id))
    }

    /** AC-JOG-13 critério 2: só aparece o tutor apresentado (cartão/vídeo visto, ou já com lições feitas). */
    @Test fun onlyPresentedTutorsAreOffered() {
        assertEquals(emptyList(), presentedTutorIds(seen = emptySet(), lessons = LessonsProgress()))
        assertEquals(listOf("sarah"), presentedTutorIds(seen = setOf("sarah"), lessons = LessonsProgress()))
        val raffiStarted = LessonsProgress().with("raffi", LessonProgress(completed = 1))
        assertEquals(listOf("sarah", "raffi"), presentedTutorIds(seen = setOf("sarah"), lessons = raffiStarted))
        assertFalse("carol" in presentedTutorIds(seen = setOf("sarah", "raffi"), lessons = raffiStarted))
    }

    /** AC-JOG-13 critério 5: sem tutor escolhido a partida é a do motor (AC-JOG-12). */
    @Test fun setupWithoutTutorKeepsTheEngineGame() {
        val setup = FreeMatchSetup(EngineKind.STOCKFISH, 600, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO)
        assertNull(setup.tutorId)
    }

    /** AC-JOG-13 critério 3 (QA #792): com o Elo do jogador no piso do Maia (1100) o Fácil tem de ser mais fácil que o Médio. */
    @Test fun easyIsEasierThanMediumAtTheMaiaFloor() {
        fun spec(level: FreeLevel): app.chesstier.engine.OpponentSpec {
            val kind = freeOpponentKind(FreeOpponent.Engine, EngineKind.HUMAN_MAIA, 1100, level)
            return freeOpponentSpec(kind, freeOpponentElo(FreeOpponent.Engine, EngineKind.HUMAN_MAIA, 1100, level))
        }
        assertEquals(1000, freeOpponentElo(FreeOpponent.Engine, EngineKind.HUMAN_MAIA, 1100, FreeLevel.EASIER))
        assertEquals(EngineKind.STOCKFISH, spec(FreeLevel.EASIER).kind)
        assertEquals(1100, spec(FreeLevel.SAME).elo)
        assertEquals(1200, spec(FreeLevel.HARDER).elo)
        assertTrue(spec(FreeLevel.EASIER).elo < spec(FreeLevel.SAME).elo)
    }
}

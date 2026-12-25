package app.chesstier.training.session

import app.chesstier.training.learn.Chapter
import app.chesstier.training.learn.Chapters
import app.chesstier.training.learn.WhyLine
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val LONG_WHY = "O peão central ocupa o meio do tabuleiro, abre caminho para o bispo e para a dama e ainda tira espaço do adversário."
private fun stu(san: String, plan: String? = "Plano de $san.", why: String = "Porque $san ajuda.") = PackMove(san, why, plan, listOf("centro"), "Ele responde.")
private val SAN = listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "c3", "Nf6", "d4", "exd4")
private val MOVES = SAN.mapIndexed { i, s -> if (i % 2 == 0) stu(s) else PackMove(s) }
private val STEPS = listOf("e2" to "e4", "g1" to "f3", "f1" to "c4", "c2" to "c3", "d2" to "d4")
private fun pack(moves: List<PackMove> = MOVES) = TrainingPack(1, "t", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Centro rápido.", "Roque."), listOf(PackLine("p", "Principal", moves)), eco = "C50")
private fun flow(p: TrainingPack = pack(), chapter: Chapter? = null, onQuiz: (Boolean) -> Unit = {}) =
    TrainingFlow(p, assertNotNull(TrainingSession.of(p, chapter = chapter)), onQuiz = onQuiz)
private fun TrainingFlow.rest() { while (settling != null) settled() }
private fun TrainingFlow.right(i: Int) { assertIs<TrainingAnswer.Right>(play(STEPS[i].first, STEPS[i].second)); rest() }
private val NO_PLAN = MOVES.map { if (it.why != null) it.copy(plan = null, tags = emptyList()) else it }

class TrainingFlowLearnTest {
    /** AC-ACA-21: depois do lance certo o porquê aparece em uma linha (sem plano no pacote, não há pergunta). */
    @Test fun afterTheRightMoveTheWhyShowsAsOneLineWithTheRestBehindSeeMore() {
        val p = pack(MOVES.mapIndexed { i, m -> if (i == 0) stu("e4", plan = null, why = LONG_WHY).copy(tags = emptyList()) else m })
        val f = flow(p).also { it.start() }
        f.right(0)
        val v = assertIs<TrainingView.Run>(f.view())
        val learned = assertNotNull(v.learned)
        assertEquals(WhyLine.of(LONG_WHY), learned.line); assertTrue(learned.line.truncated)
        assertEquals("e4", learned.why.san); assertTrue(learned.hasMore)
        assertNull(learned.quiz)
    }

    @Test fun theWhyOfThePreviousMoveLeavesWhenTheStudentPlaysTheNext() {
        val f = flow(pack(NO_PLAN.mapIndexed { i, m -> if (i == 0) m.copy(why = "Curto.") else m })).also { it.start() }
        f.right(0); assertEquals(WhyLine("Curto.", false), assertIs<TrainingView.Run>(f.view()).learned?.line)
        f.right(1); assertEquals("Porque Nf3 ajuda.", assertIs<TrainingView.Run>(f.view()).learned?.line?.text)
    }

    @Test fun aMistakeClearsWhatWasLearned() {
        val f = flow(pack(NO_PLAN)).also { it.start() }
        f.right(0)
        assertIs<TrainingAnswer.Wrong>(f.play("a2", "a3"))
        assertNull(assertIs<TrainingView.Run>(f.view()).learned)
    }

    /** AC-ACA-22: a pergunta vem depois do lance, antes do plano; não trava o tabuleiro. */
    @Test fun theFirstGuidedMoveWithAPlanAsksThreeOptionsAndDoesNotHoldTheBoard() {
        val f = flow().also { it.start() }
        f.right(0)
        val learned = assertNotNull(assertIs<TrainingView.Run>(f.view()).learned)
        val q = assertNotNull(learned.quiz)
        assertEquals(3, q.options.size); assertTrue(q.open); assertFalse(learned.planRevealed)
        assertEquals("Plano de e4.", q.options[q.correct]); assertTrue(q.options.all { it.startsWith("Plano de ") })
        assertTrue(f.acceptsMoves)
    }

    @Test fun playingOnWithoutAnsweringSkipsTheQuizWithoutPayingOrChangingTheCombo() {
        val paid = mutableListOf<Boolean>()
        val f = flow(onQuiz = { paid += it }).also { it.start() }
        f.right(0); f.right(1)
        assertNull(assertIs<TrainingView.Run>(f.view()).learned?.quiz)
        assertTrue(paid.isEmpty()); assertEquals(2, f.combo.streak)
        assertFalse(f.answerQuiz(0))
    }

    @Test fun aRightAnswerRaisesTheComboPaysAndRevealsThePlan() {
        val paid = mutableListOf<Boolean>()
        val f = flow(onQuiz = { paid += it }).also { it.start() }
        f.right(0)
        val q = assertNotNull(assertIs<TrainingView.Run>(f.view()).learned?.quiz)
        assertTrue(f.answerQuiz(q.correct)); assertEquals(listOf(true), paid)
        assertEquals(2, f.combo.streak)
        val learned = assertNotNull(assertIs<TrainingView.Run>(f.view()).learned)
        val after = assertNotNull(learned.quiz)
        assertTrue(after.right); assertEquals("Plano de e4.", after.options[after.correct]); assertTrue(learned.planRevealed)
    }

    @Test fun aWrongAnswerBreaksTheComboPaysNothingAndStillShowsTheRightPlan() {
        val paid = mutableListOf<Boolean>()
        val f = flow(onQuiz = { paid += it }).also { it.start() }
        f.right(0)
        val q = assertNotNull(assertIs<TrainingView.Run>(f.view()).learned?.quiz)
        assertFalse(f.answerQuiz((q.correct + 1) % 3)); assertEquals(listOf(false), paid)
        assertEquals(0, f.combo.streak)
        val after = assertNotNull(assertIs<TrainingView.Run>(f.view()).learned?.quiz)
        assertFalse(after.right); assertEquals("Plano de e4.", after.options[after.correct])
        assertFalse(f.answerQuiz(q.correct), "so se responde uma vez")
    }

    @Test fun onlyOneQuestionPerChapter() {
        val f = flow().also { it.start() }
        f.right(0); f.answerQuiz(0)
        f.right(1)
        assertNull(assertIs<TrainingView.Run>(f.view()).learned?.quiz)
    }

    @Test fun withoutPlansThereIsNoQuiz() {
        val f = flow(pack(NO_PLAN)).also { it.start() }
        f.right(0)
        assertNull(assertIs<TrainingView.Run>(f.view()).learned?.quiz)
        assertFalse(f.answerQuiz(0))
    }

    @Test fun theQuizAndItsAnswerSurviveARestore() {
        val paid = mutableListOf<Boolean>()
        fun fresh(pay: (Boolean) -> Unit = {}) = TrainingFlow(pack(), assertNotNull(TrainingSession.of(pack())), onQuiz = pay)
        val f = fresh { paid += it }.also { it.start() }
        f.right(0)
        assertEquals(f.view(), fresh().also { it.restore(f.saved) }.view())
        val q = assertNotNull(assertIs<TrainingView.Run>(f.view()).learned?.quiz); f.answerQuiz(q.correct)
        val after = fresh { paid += it }.also { it.restore(f.saved) }
        assertEquals(f.view(), after.view()); assertEquals(f.combo, after.combo)
        assertEquals(listOf(true), paid, "replay does not pay twice")
    }

    /** AC-ACA-23: cada capítulo treina só os seus lances, a partir da posição certa. */
    @Test fun aChapterTrainsOnlyItsMovesFromTheRightPosition() {
        val f = flow(chapter = Chapter(2, 2, 3)).also { it.start() }
        f.rest()
        val v = assertIs<TrainingView.Run>(f.view())
        assertEquals(3, v.total); assertEquals(1, v.step)
        assertEquals("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3", v.fen)
        assertIs<TrainingAnswer.Right>(f.play("f1", "c4")); f.rest()
        assertEquals(2, assertIs<TrainingView.Run>(f.view()).step)
    }

    @Test fun aChapterIntroCountsOnlyItsMoves() {
        assertEquals(3, assertIs<TrainingView.Intro>(flow(chapter = Chapter(2, 2, 3)).view()).moves)
        assertEquals(5, assertIs<TrainingView.Intro>(flow().view()).moves)
    }

    /** AC-ACA-23: estrelas pela regra do AC-AUL-45 (sem ajuda e sem erro = 3). */
    @Test fun starsFollowHelpAndMistakes() {
        fun alone() = flow(pack(NO_PLAN), Chapter(1, 0, 2)).also { it.start(); it.right(0); it.right(1) }
        assertEquals(3, alone().stars)
        assertEquals(2, alone().also { assertIs<TrainingAnswer.Wrong>(it.play("a2", "a3")) }.stars)
        assertEquals(1, alone().also { it.askForHelp() }.stars)
    }
}

package app.chesstier.training.session

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val trainingDir = File("../composeApp/src/commonMain/composeResources/files/training")
private fun packs(): List<Pair<String, TrainingPack>> =
    trainingDir.walkTopDown().filter { it.extension == "json" }.sortedBy { it.path }
        .map { it.path to assertNotNull(TrainingPackReader.parse(it.readText()), it.path) }.toList()

/** How the student behaves on each position (0-based count of positions seen so far in the whole session). */
private enum class Policy {
    ALL_RIGHT, WRONG_THEN_RIGHT, HELP_THEN_RIGHT, WRONG_THEN_HELP_THEN_RIGHT, ALTERNATE, ONLY_CARDS_MISSED,
}

/** A legal move that is not the line's, or null when there is none. */
private fun wrongMove(fen: String, avoid: Move): Move? =
    ChessGame.fromFen(fen).legalMoves().firstOrNull { it != avoid }

/** The screen plays each board sequence and calls settled(); until then the flow answers NotNow to moves. */
private fun TrainingFlow.letBoardSettle() { var n = 0; while (settling != null) { check(n++ < 1_000) { "board never settles ($stage)" }; view(); settled() }; view() }

/** Plays the whole session through [TrainingFlow], reading the view after every action as the screen does. Returns the actions taken. */
private fun walk(pack: TrainingPack, policy: Policy): Int {
    val session = assertNotNull(TrainingSession.of(pack), "no session")
    val flow = TrainingFlow(pack, session)
    flow.view(); flow.start(); flow.letBoardSettle()
    var actions = 0
    var seen = 0
    val missesByStage = mutableMapOf<TrainingStage, Int>()
    while (flow.stage != TrainingStage.DONE) {
        check(actions++ < 20_000) { "session does not end (${flow.stage})" }
        val fen = flow.fen
        val n = seen++
        val onCard = flow.stage == TrainingStage.PILE
        val misses = when (policy) {
            Policy.ALL_RIGHT -> false
            Policy.ONLY_CARDS_MISSED -> onCard
            else -> true
        }
        val mode = when (policy) {
            Policy.WRONG_THEN_RIGHT -> 0
            Policy.HELP_THEN_RIGHT -> 1
            Policy.WRONG_THEN_HELP_THEN_RIGHT -> 2
            Policy.ALTERNATE, Policy.ONLY_CARDS_MISSED -> n % 3
            Policy.ALL_RIGHT -> -1
        }
        // A student that misses at most twice per stage, so every stage can end.
        if (misses && flow.stage != TrainingStage.GUIDED && n % 2 == 0 && (missesByStage[flow.stage] ?: 0) < 2) {
            missesByStage.merge(flow.stage, 1, Int::plus)
            if (mode == 0 || mode == 2) wrongMove(fen, assertNotNull(session.lineMove))?.let { assertIs<TrainingAnswer.Wrong>(flow.play(it.from, it.to, it.promotion), "$fen played $it"); flow.letBoardSettle() }
            if (mode == 1 || mode == 2) { flow.askForHelp(); flow.letBoardSettle() }
        }
        val line = assertNotNull(session.lineMove)
        assertIs<TrainingAnswer.Right>(flow.play(line.from, line.to, line.promotion), "${pack.title} [$policy] stage ${flow.stage} at ${flow.fen}: $line")
        flow.letBoardSettle()
    }
    assertIs<TrainingView.Done>(flow.view())
    assertTrue(flow.claimCompletion()); assertTrue(!flow.claimCompletion())
    return actions
}

// AC-TRE-05 (docs/aceite/treino.md, #491): o monte não fecha o app ao tocar Continuar. Os 69 pacotes rodam a sessão
// inteira (intro, guiado, sozinho, difíceis, repetir, monte, fim) chamando view() como a tela; qualquer exceção reprova.
class ShippedFullSessionTest {
    @Test fun thereAre69Packs() = assertEquals(69, packs().size)

    @Test fun everyShippedPackRunsToTheEndInEveryCombination() {
        val failures = mutableListOf<String>()
        for ((path, pack) in packs()) for (policy in Policy.entries) {
            try { walk(pack, policy) } catch (e: Throwable) { failures += "pacote $path, política $policy: $e\n" + e.stackTraceToString().lines().take(8).joinToString("\n") }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n---\n"))
    }
}

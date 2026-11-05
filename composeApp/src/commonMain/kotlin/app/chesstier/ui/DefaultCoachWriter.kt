package app.chesstier.ui

import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.resources.Res
import kotlin.random.Random
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Caminho do banco de frases de uma coach, em `composeResources/files`. */
fun phraseBankPath(coachId: String) = "files/coach/$coachId/pt-BR.json"

/**
 * Redator padrão do app: frases por templates, offline. O banco de cada coach é lido do
 * recurso na primeira fala (a leitura é suspend) e fica em memória.
 */
@OptIn(ExperimentalResourceApi::class)
fun createDefaultCoachWriter(random: Random): CoachWriter = BankLoadingWriter(random) { coachId ->
    PhraseBank.parse(Res.readBytes(phraseBankPath(coachId)).decodeToString())
}

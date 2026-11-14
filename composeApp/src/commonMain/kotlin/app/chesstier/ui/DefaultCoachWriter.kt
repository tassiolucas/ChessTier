package app.chesstier.ui

import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.resources.Res
import kotlin.random.Random
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Caminho do banco de frases de uma coach, em `composeResources/files`. */
fun phraseBankPath(coachId: String) = "files/coach/$coachId/pt-BR.json"

/** Livro de aberturas (Lichess, CC0) em `composeResources/files`; gerado por `tools/openings/fetch.sh`. */
const val OPENINGS_PATH = "files/openings/openings.tsv"

/** Instala o livro completo no [OpeningBook] (a leitura é suspend). Falha de leitura mantém o livro embutido. */
@OptIn(ExperimentalResourceApi::class)
suspend fun installOpeningBook() {
    if (openingBookInstalled) return
    val tsv = runCatching { Res.readBytes(OPENINGS_PATH).decodeToString() }.getOrNull() ?: return
    OpeningBook.install(OpeningIndex(OpeningCatalog.parse(tsv)))
    openingBookInstalled = true
}

private var openingBookInstalled = false

/**
 * Redator padrão do app: frases por templates, offline. O banco de cada coach é lido do
 * recurso na primeira fala (a leitura é suspend) e fica em memória.
 */
@OptIn(ExperimentalResourceApi::class)
fun createDefaultCoachWriter(random: Random): CoachWriter = BankLoadingWriter(random) { coachId ->
    installOpeningBook()
    PhraseBank.parse(Res.readBytes(phraseBankPath(coachId)).decodeToString())
}

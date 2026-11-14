package app.chesstier.ui

import app.chesstier.analysis.OpeningBookLoader
import app.chesstier.analysis.OpeningIdeasLoader
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.OpeningIdeaWriter
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlin.random.Random
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Caminho do banco de frases de uma coach, em `composeResources/files`. */
fun phraseBankPath(coachId: String) = "files/coach/$coachId/pt-BR.json"

/** Livro de aberturas (Lichess, CC0) em `composeResources/files`; gerado por `tools/openings/fetch.sh`. */
const val OPENINGS_PATH = "files/openings/openings.tsv"

/** Carregador do livro completo: roda em `Dispatchers.Default`, nunca na Main; a fala não espera por ele. */
@OptIn(ExperimentalResourceApi::class)
private val openingBookLoader = OpeningBookLoader(
    read = { Res.readBytes(OPENINGS_PATH).decodeToString() },
    dispatcher = Dispatchers.Default,
)

/** Ideias por família (`ideas.json`): também fora da Main; sem elas a coach diz só o nome da abertura. */
const val OPENING_IDEAS_PATH = "files/openings/ideas.json"

@OptIn(ExperimentalResourceApi::class)
private val openingIdeasLoader = OpeningIdeasLoader(
    read = { Res.readBytes(OPENING_IDEAS_PATH).decodeToString() },
    dispatcher = Dispatchers.Default,
)

/** Dispara a carga do livro em segundo plano (idempotente). */
fun installOpeningBook() = openingBookLoader.start()

/**
 * Redator padrão do app: frases por templates, offline. O banco de cada coach é lido do
 * recurso na primeira fala (a leitura é suspend) e fica em memória.
 */
@OptIn(ExperimentalResourceApi::class)
fun createDefaultCoachWriter(random: Random): CoachWriter {
    installOpeningBook()
    openingIdeasLoader.start()
    val bankWriter = BankLoadingWriter(random) { coachId ->
        PhraseBank.parse(Res.readBytes(phraseBankPath(coachId)).decodeToString())
    }
    return OpeningIdeaWriter(bankWriter) { openingIdeasLoader.ideas }
}

package app.chesstier.ui

import app.chesstier.analysis.OpeningBookLoader
import app.chesstier.analysis.OpeningIdeasLoader
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.coach.writer.OpeningIdeaWriter
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlin.random.Random
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Caminho do banco de frases de uma coach, em `composeResources/files`. */
fun phraseBankPath(coachId: String) = "files/coach/$coachId/pt-BR.json"

/**
 * Índice pré-processado do livro de aberturas (Lichess, CC0): gerado de `openings.tsv` (`tools/openings/fetch.sh`) pelo
 * `OpeningIdxFileTest` (`UPDATE_OPENING_IDX=1`). O app não lê o `.tsv`.
 */
const val OPENINGS_PATH = "files/openings/openings.idx"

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

/** Livro de aberturas por posição (#522): o embutido, gerado por `tools/openings/build_book.py`; o `openings/book` do R2 entra à frente quando houver leitor. */
const val OPENING_BOOK_PATH = "files/openings/book.txt"

@OptIn(ExperimentalResourceApi::class)
val openingBookSources = app.chesstier.openings.book.OpeningBookSources(
    listOf({ Res.readBytes(OPENING_BOOK_PATH).decodeToString() }),
)

/** Dispara a carga do livro em segundo plano (idempotente). */
fun installOpeningBook() = openingBookLoader.start()

/** Espera o livro completo terminar de carregar (testes que precisam de um livro estável, ver `PrintGate`). */
suspend fun awaitOpeningBook() = openingBookLoader.join()

/** Quem já tem catálogo de falas (`eventos` + `bordoes` no mesmo JSON do banco): só a Sarah (#577); os outros tutores seguem pelo banco. */
val CATALOG_COACHES = setOf("sarah")

/**
 * Redator padrão do app: frases por templates, offline. O banco de cada coach é lido do
 * recurso na primeira fala (a leitura é suspend) e fica em memória. Com [useCatalog] (padrão), a Sarah fala pelo catálogo
 * (frase inteira + bordão, #577) e o que ele não cobre cai no banco; `false` devolve o comportamento anterior.
 */
@OptIn(ExperimentalResourceApi::class)
fun createDefaultCoachWriter(random: Random, useCatalog: Boolean = true): CoachWriter {
    installOpeningBook()
    app.chesstier.analysis.OpeningBook.awaitFullBook = ::awaitOpeningBook
    openingIdeasLoader.start()
    val bankWriter = BankLoadingWriter(
        random,
        loadCatalog = { coachId ->
            if (useCatalog && coachId in CATALOG_COACHES) EventCatalog.parse(Res.readBytes(phraseBankPath(coachId)).decodeToString()) else null
        },
        loadBank = { coachId -> PhraseBank.parse(Res.readBytes(phraseBankPath(coachId)).decodeToString()) },
    )
    return OpeningIdeaWriter(bankWriter) { openingIdeasLoader.ideas }
}

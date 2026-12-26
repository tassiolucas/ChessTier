package app.chesstier.ui.lessons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.chesstier.TrainingFacade
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.TouchedSelection
import app.chesstier.academy.TouchedTopics
import app.chesstier.academy.openings.OpeningHistory
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.academy.training.LocalTrainingPacks
import app.chesstier.mistakes.MistakeThemes
import app.chesstier.platform.currentTimeMillis
import app.chesstier.ui.academy.tactics.tacticsThemeText
import app.chesstier.ui.openingBookSources
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The subjects the player touched and does not master (#467), read off the main thread each time the Treino livre list opens or the
 * saved progress changes. Null while it loads and when anything fails: the screen is then exactly as it was. Subjects the theme list
 * already shows as a mistake theme are left out.
 */
@Composable
fun rememberTouchedSelection(facade: TrainingFacade): TouchedSelection? {
    val knowledge by facade.knowledge.collectAsState()
    val games by facade.recentGames.collectAsState()
    val stars by facade.chapters.book.collectAsState()
    val mistakes by facade.mistakes.collectAsState()
    val packs = LocalTrainingPacks.current
    val themeNames = TacticsCatalog.themes.associate { it.key to tacticsThemeText(it.key, "name") }
    val listed = remember(mistakes) { facade.mistakeThemes().map { MistakeThemes.keyOf(it.theme) }.toSet() }
    var selection by remember { mutableStateOf<TouchedSelection?>(null) }
    LaunchedEffect(knowledge, games, stars, listed) {
        selection = try {
            withContext(Dispatchers.Default) {
                val tree = openingBookSources.load()?.tree
                val read = tree?.let { OpeningHistory.read(games, it) }.orEmpty()
                val ids = OpeningHistory.packIds(read) + TouchedTopics.startedPackIds(stars)
                val loaded = ids.mapNotNull { id -> packs.pack("openings", id)?.let { id to it } }.toMap()
                val sources = listOf(
                    TouchedTopics.fromPlayedOpenings(read, loaded) { id, chapter -> stars.of(id, chapter) },
                    TouchedTopics.fromChapters(stars, loaded),
                    TouchedTopics.fromKnowledge(knowledge),
                    TouchedTopics.fromResume(facade.academyStore.resume(), { area, id ->
                        if (area == AcademyAreaId.ENDGAMES) id in facade.endgamesArea.done() else facade.middlegameProgress.isDone(id)
                    }, currentTimeMillis()),
                )
                TouchedTopics.select(sources.flatMap { it.topics }, alreadyListed = { TouchedTopics.isListedAsMistakeTheme(it, listed, themeNames) })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null // a bonus section: a broken save or pack must never break the Treino livre
        }
    }
    return selection
}

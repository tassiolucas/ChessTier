package app.chesstier.ui.lessons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.chesstier.TrainingFacade
import app.chesstier.academy.AcademyAreaId
import app.chesstier.academy.TouchedSelection
import app.chesstier.academy.TouchedTopics
import app.chesstier.academy.mastery.Mastery
import app.chesstier.academy.tactics.TacticsCatalog
import app.chesstier.academy.training.computeHistoryInsights
import app.chesstier.academy.training.loadPackFacts
import app.chesstier.academy.training.quietly
import app.chesstier.mistakes.MistakeThemes
import app.chesstier.platform.currentTimeMillis
import app.chesstier.ui.academy.tactics.tacticsThemeText

/**
 * The subjects the player touched and does not master (#467). Everything is read from what is already saved at the first composition, so the
 * section is in the first frame or not at all; what is not saved yet (the history reading, the facts of an opening) is computed in the background
 * and shows from the next open. Subjects the theme list already shows as a mistake theme are left out.
 */
@Composable
fun rememberTouchedSelection(facade: TrainingFacade): TouchedSelection {
    val knowledge by facade.knowledge.collectAsState()
    val games by facade.recentGames.collectAsState()
    val stars by facade.chapters.book.collectAsState()
    val mistakes by facade.mistakes.collectAsState()
    val mastery by facade.academyMastery.book.collectAsState()
    val access = facade.historyInsights
    val themeNames = TacticsCatalog.themes.associate { it.key to tacticsThemeText(it.key, "name") }
    val listed = remember(mistakes) { facade.mistakeThemes().map { MistakeThemes.keyOf(it.theme) }.toSet() }
    val insights = remember(games) { access.ready(games) }
    val facts = remember(games, stars) { access.packFacts() }
    LaunchedEffect(games, stars) {
        quietly {
            access.refresh(games) { computeHistoryInsights(games, it) }
            val ids = TouchedTopics.startedPackIds(stars) + access.ready(games)?.played?.map { it.packId }.orEmpty()
            access.refreshPackFacts(ids) { loadPackFacts(it) }
        }
    }
    return remember(knowledge, stars, mastery, listed, insights, facts) {
        val sources = listOf(
            TouchedTopics.fromPlayedOpenings(insights?.played.orEmpty(), facts, { id, chapter -> stars.of(id, chapter) }) { id -> mastery.of("openings", id).mastery == Mastery.GOLD },
            TouchedTopics.fromChapters(stars, facts),
            TouchedTopics.fromKnowledge(knowledge),
            TouchedTopics.fromResume(facade.academyStore.resume(), { area, id ->
                if (area == AcademyAreaId.ENDGAMES) id in facade.endgamesArea.done() else facade.middlegameProgress.isDone(id)
            }, currentTimeMillis()),
        )
        TouchedTopics.select(sources.flatMap { it.topics }, alreadyListed = { TouchedTopics.isListedAsMistakeTheme(it, listed, themeNames) })
    }
}

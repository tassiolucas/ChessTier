package app.chesstier.academy

import app.chesstier.academy.openings.PackFacts
import app.chesstier.academy.openings.PlayedFacts
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.KnowledgeTree
import app.chesstier.knowledge.Track
import app.chesstier.mistakes.MistakeThemes
import app.chesstier.navigation.Destination
import app.chesstier.platform.epochMillisOfIso
import app.chesstier.stars.StarBook
import app.chesstier.training.learn.ChapterMastery
import app.chesstier.training.learn.Medal
import app.chesstier.academy.tactics.TacticsCatalog

/** Why a topic is on the list, in what the app recorded about it and nothing else (#467). The screen words it. */
sealed interface TopicReason {
    /** [done] of the [needed] games with good use (or, when [avoiding], games in a row without the mistake). */
    data class KnowledgeUse(val done: Int, val needed: Int, val avoiding: Boolean) : TopicReason
    data object KnowledgePresented : TopicReason
    data object KnowledgePracticing : TopicReason
    data class PlayedInGames(val count: Int, val window: Int) : TopicReason
    data class ChaptersDone(val done: Int, val total: Int) : TopicReason
    data object ChaptersNeedStars : TopicReason
    data object Started : TopicReason
}

/**
 * A subject the player touched and does not master yet, with the real place that trains it. [themeKey] is the tactics theme when the
 * destination is one (the screen then names it as the Academia does); [title] is the fallback name.
 */
data class TouchedTopic(
    val area: AcademyAreaId,
    val title: String,
    val reason: TopicReason,
    val destination: Destination.FullScreen,
    val touchedAtMs: Long,
    val themeKey: String? = null,
) {
    /** The same subject from two sources shares a key: one opening is one subject whichever line points at it. */
    val key: String get() = (destination as? Destination.OpeningTrain)?.let { "opening:${it.id}" } ?: destination.key
}

/** What a source found, and the ids of the knowledge nodes it left out because the Academia has nowhere to train them. */
class TopicSource(val topics: List<TouchedTopic>, val withoutDestination: List<String> = emptyList())

/** [shown] is the first screenful; [rest] is what "ver mais" reveals. Nothing is dropped. */
class TouchedSelection(val shown: List<TouchedTopic>, val rest: List<TouchedTopic>) {
    val all: List<TouchedTopic> get() = shown + rest
    val isEmpty: Boolean get() = shown.isEmpty()
}

/**
 * Treino livre's list of subjects the player touched and does not master (#467). Pure: the sources read what the app already saves
 * (knowledge tree, local games, opening chapters, the last Academia lesson) and [select] dedupes, orders and cuts.
 */
object TouchedTopics {
    const val SHOWN = 6

    private fun areaOf(d: Destination.FullScreen): AcademyAreaId? = when (d) {
        is Destination.OpeningTrain -> AcademyAreaId.OPENINGS
        is Destination.AcademyTacticsPlay -> AcademyAreaId.TACTICS
        is Destination.AcademyArea -> AcademyAreaId.fromKey(d.areaId)
        else -> null
    }

    /** A lesson opened from the Treino livre gives Back straight to it, not to the area's list first. */
    private fun fromTreinoLivre(d: Destination.FullScreen): Destination.FullScreen = if (d is Destination.AcademyArea) d.copy(direct = true) else d

    /** Knowledge nodes the player was presented to or is practicing; LOCKED never touched, MASTERED is done. */
    fun fromKnowledge(book: KnowledgeBook): TopicSource {
        val topics = mutableListOf<TouchedTopic>()
        val left = mutableListOf<String>()
        for (node in KnowledgeTree.nodes) {
            val p = book.of(node.id)
            if (p.state != KnowledgeState.PRESENTED && p.state != KnowledgeState.PRACTICING) continue
            val theme = node.takeIf { it.track == Track.TACTICS }?.puzzleThemes?.firstOrNull { TacticsCatalog.byKey(it) != null }
            val destination = ((node.concepts + node.oppositeConcepts).firstNotNullOfOrNull { AcademyLinks.chipFor(it)?.destination }
                ?: theme?.let { Destination.AcademyTacticsPlay("theme:$it") })?.let(::fromTreinoLivre)
            val area = destination?.let(::areaOf)
            if (destination == null || area == null) { left += node.id; continue }
            val needed = node.masteryRule.gamesToMaster
            val reason = when {
                p.state == KnowledgeState.PRESENTED -> TopicReason.KnowledgePresented
                p.gamesUsed > 0 -> TopicReason.KnowledgeUse(p.gamesUsed, needed, avoiding = node.concepts.isEmpty())
                else -> TopicReason.KnowledgePracticing
            }
            val key = (destination as? Destination.AcademyTacticsPlay)?.mode?.removePrefix("theme:")
            topics += TouchedTopic(area, node.title, reason, destination, epochMillisOfIso(p.lastSeenAt) ?: 0L, themeKey = key)
        }
        return TopicSource(topics, left)
    }

    /** Gold on every chapter of [facts] (an opening with no chapters has no chapter stars, so it is never gold here). */
    private fun isGold(facts: PackFacts?, starsOf: (packId: String, chapter: Int) -> Int): Boolean =
        facts != null && facts.chapters > 0 && ChapterMastery.of((1..facts.chapters).map { starsOf(facts.id, it) }) == Medal.GOLD

    /** Openings the player plays (the history's rules) that are not gold yet; the line to train is the one with most trouble. */
    fun fromPlayedOpenings(
        played: List<PlayedFacts>, facts: Map<String, PackFacts>, starsOf: (String, Int) -> Int,
        /** True when the opening has no chapters and its single training reached gold (AC-ACA-26): it is mastered too. */
        goldWithoutChapters: (String) -> Boolean = { false },
    ): TopicSource =
        TopicSource(
            // An opening whose facts are not saved yet waits (it could be gold): it shows from the next open.
            played.filter { facts[it.packId] != null && !isGold(facts[it.packId], starsOf) && !(facts.getValue(it.packId).chapters == 0 && goldWithoutChapters(it.packId)) }.map {
                TouchedTopic(
                    AcademyAreaId.OPENINGS, it.title, TopicReason.PlayedInGames(it.games, it.window),
                    Destination.OpeningTrain(it.packId, it.lineId), it.lastPlayedAtMs ?: 0L,
                )
            },
        )

    /** Ids of the openings with at least one chapter done, for the caller to have their facts. */
    fun startedPackIds(stars: StarBook): Set<String> = stars.best.keys.map { it.substringBeforeLast(':') }.toSet()

    /** Openings with chapters started and not gold ("começou e não terminou", or finished without the stars for gold). Openings whose facts are unknown wait. */
    fun fromChapters(stars: StarBook, facts: Map<String, PackFacts>): TopicSource {
        val topics = startedPackIds(stars).mapNotNull { id ->
            val f = facts[id]?.takeIf { it.chapters > 0 } ?: return@mapNotNull null
            val each = (1..f.chapters).map { stars.of(id, it) }
            if (each.none { it > 0 } || ChapterMastery.of(each) == Medal.GOLD) return@mapNotNull null
            val done = each.count { it > 0 }
            TouchedTopic(
                AcademyAreaId.OPENINGS, f.title, if (done < f.chapters) TopicReason.ChaptersDone(done, f.chapters) else TopicReason.ChaptersNeedStars,
                Destination.OpeningTrain(id), 0L,
            )
        }
        return TopicSource(topics)
    }

    /**
     * The lesson the player last opened in Middlegame or Endgames and has not finished. Those areas only save what is done, so this is the
     * one "started" item the app knows; it counts as the newest touch ([nowMs]). Tactics and openings have no "finished" to compare with.
     */
    fun fromResume(resume: AcademyResume?, isDone: (AcademyAreaId, String) -> Boolean, nowMs: Long): TopicSource {
        val area = AcademyAreaId.fromKey(resume?.areaKey)
        if (resume == null || (area != AcademyAreaId.MIDDLEGAME && area != AcademyAreaId.ENDGAMES) || isDone(area, resume.itemId)) return TopicSource(emptyList())
        val destination = Destination.forResume(resume)?.takeIf(AcademyLinks::exists)?.let(::fromTreinoLivre) ?: return TopicSource(emptyList())
        return TopicSource(listOf(TouchedTopic(area, resume.title, TopicReason.Started, destination, nowMs)))
    }

    /**
     * True when the "Seus erros por tema" list already shows this subject: a mistake theme ([listedKeys], as `MistakeThemes.keyOf`) named
     * like the topic, or like the Academia's name for its tactics theme ([themeNames], theme key to name).
     */
    fun isListedAsMistakeTheme(topic: TouchedTopic, listedKeys: Set<String>, themeNames: Map<String, String>): Boolean =
        MistakeThemes.keyOf(topic.title) in listedKeys || topic.themeKey?.let { themeNames[it] }?.let { MistakeThemes.keyOf(it) in listedKeys } == true

    /**
     * One item per subject (the most recent source wins), minus what [alreadyListed] says the screen shows elsewhere, newest first
     * with the areas taking turns so no area fills the list. [limit] cuts [TouchedSelection.shown]; the cut part stays in `rest`.
     */
    fun select(candidates: List<TouchedTopic>, alreadyListed: (TouchedTopic) -> Boolean = { false }, limit: Int = SHOWN): TouchedSelection {
        val unique = candidates.withIndex().groupBy { it.value.key }.values
            .map { group -> group.maxWith(compareBy<IndexedValue<TouchedTopic>> { it.value.touchedAtMs }.thenByDescending { it.index }).value }
            .filterNot(alreadyListed)
        val byArea = unique.groupBy { it.area }.mapValues { (_, list) ->
            ArrayDeque(list.sortedWith(compareByDescending<TouchedTopic> { it.touchedAtMs }.thenBy { it.title }.thenBy { it.key }))
        }
        val turns = byArea.entries.sortedWith(compareByDescending<Map.Entry<AcademyAreaId, ArrayDeque<TouchedTopic>>> { it.value.first().touchedAtMs }.thenBy { it.key.ordinal }).map { it.value }
        val ordered = mutableListOf<TouchedTopic>()
        while (turns.any { it.isNotEmpty() }) turns.forEach { queue -> queue.removeFirstOrNull()?.let(ordered::add) }
        return TouchedSelection(ordered.take(limit), ordered.drop(limit))
    }
}

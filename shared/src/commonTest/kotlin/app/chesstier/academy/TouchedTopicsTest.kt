package app.chesstier.academy

import app.chesstier.academy.openings.HistoryInsights
import app.chesstier.academy.openings.OpeningGame
import app.chesstier.academy.openings.PackFacts
import app.chesstier.history.MatchOutcome
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.navigation.Destination
import app.chesstier.openings.book.LineKind
import app.chesstier.openings.book.Recognition
import app.chesstier.stars.StarBook
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private fun book(vararg p: Pair<String, KnowledgeProgress>) = KnowledgeBook(progress = mapOf(*p))
private fun at(id: String, state: KnowledgeState, gamesUsed: Int = 0, seen: String = "") = id to KnowledgeProgress(id, state, gamesUsed = gamesUsed, lastSeenAt = seen)

private fun topic(area: AcademyAreaId, name: String, at: Long, dest: Destination.FullScreen = Destination.AcademyTacticsPlay("theme:$name")) =
    TouchedTopic(area, name, TopicReason.Started, dest, at)

private fun stu(san: String) = PackMove(san, "Porque $san ajuda.", "Plano.", listOf("centro"), "Ele responde.")
private fun opp(san: String) = PackMove(san)

/** Nine moves of the student: two chapters (4 to 6 moves each). */
private val LONG = TrainingPack(
    1, "italiana", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Centro."), eco = "C50",
    lines = listOf(
        PackLine(
            "principal", "Italiana",
            listOf(stu("e4"), opp("e5"), stu("Nf3"), opp("Nc6"), stu("Bc4"), opp("Bc5"), stu("c3"), opp("Nf6"), stu("d3"), opp("d6"), stu("Nbd2"), opp("a6"), stu("O-O"), opp("O-O"), stu("Bb3"), opp("Ba7"), stu("h3")),
        ),
    ),
)

private val FACTS = mapOf("italiana" to PackFacts.of(LONG))
private fun played(games: List<OpeningGame>) = HistoryInsights.build("x", games, mapOf("italiana" to LONG)).played

private fun game(lost: Boolean = false, atMs: Long? = null) = OpeningGame(
    PackSide.WHITE, if (lost) MatchOutcome.LOSS else MatchOutcome.WIN,
    Recognition("C50", "Italiana", "italiana", LineKind.MAIN), listOf(Recognition("C50", "Italiana", "italiana", LineKind.MAIN)), null, atMs,
)

/** AC-ACA-28: Treino livre lists the subjects the player touched and does not master, from what the app already saves. */
class TouchedTopicsTest {
    @Test fun `AC-ACA-28 presented and practicing enter, locked and mastered do not`() {
        val src = TouchedTopics.fromKnowledge(
            book(
                at("garfo", KnowledgeState.PRESENTED), at("cravada-espeto", KnowledgeState.PRACTICING, gamesUsed = 1),
                at("oposicao", KnowledgeState.LOCKED), at("regra-do-quadrado", KnowledgeState.MASTERED, gamesUsed = 3),
            ),
        )
        assertEquals(setOf("Garfo", "Cravada e espeto"), src.topics.map { it.title }.toSet())
        assertEquals(TopicReason.KnowledgePresented, src.topics.first { it.title == "Garfo" }.reason)
        assertEquals(TopicReason.KnowledgeUse(1, 2, avoiding = false), src.topics.first { it.title == "Cravada e espeto" }.reason)
    }

    @Test fun `AC-ACA-28 a node with no place to train is left out and reported`() {
        val src = TouchedTopics.fromKnowledge(book(at("profilaxia", KnowledgeState.PRACTICING, gamesUsed = 1)))
        assertTrue(src.topics.isEmpty())
        assertEquals(listOf("profilaxia"), src.withoutDestination)
    }

    @Test fun `AC-ACA-28 every topic from knowledge opens a real place`() {
        val all = book(*app.chesstier.knowledge.KnowledgeTree.nodes.map { at(it.id, KnowledgeState.PRESENTED) }.toTypedArray())
        val src = TouchedTopics.fromKnowledge(all)
        assertTrue(src.topics.isNotEmpty())
        src.topics.forEach { assertTrue(AcademyLinks.exists(it.destination), "no real destination for ${it.title}") }
        assertEquals(app.chesstier.knowledge.KnowledgeTree.nodes.size, src.topics.size + src.withoutDestination.size)
    }

    @Test fun `AC-ACA-28 a new profile has nothing to list`() {
        assertTrue(TouchedTopics.fromKnowledge(KnowledgeBook()).topics.isEmpty())
        assertTrue(TouchedTopics.select(emptyList()).isEmpty)
        assertTrue(TouchedTopics.fromResume(null, { _, _ -> false }, 1).topics.isEmpty())
        assertTrue(TouchedTopics.fromChapters(StarBook(), FACTS).topics.isEmpty())
    }

    @Test fun `AC-ACA-28 the same subject from two sources is one item`() {
        // Open file and semi-open file are two nodes of one lesson; an opening is one subject whichever line points at it.
        val nodes = TouchedTopics.fromKnowledge(book(at("coluna-aberta", KnowledgeState.PRESENTED, seen = "2026-12-20T10:00:00Z"), at("coluna-semiaberta", KnowledgeState.PRACTICING, 1, "2026-12-21T10:00:00Z"))).topics
        assertEquals(2, nodes.size)
        val opening = listOf(
            TouchedTopic(AcademyAreaId.OPENINGS, "Italiana", TopicReason.PlayedInGames(4, 10), Destination.OpeningTrain("italiana", "pianissimo"), 500),
            TouchedTopic(AcademyAreaId.OPENINGS, "Italiana", TopicReason.ChaptersDone(1, 2), Destination.OpeningTrain("italiana"), 0),
        )
        val out = TouchedTopics.select(nodes + opening).all
        assertEquals(2, out.size)
        assertEquals(TopicReason.PlayedInGames(4, 10), out.first { it.area == AcademyAreaId.OPENINGS }.reason) // the newest source wins
    }

    @Test fun `AC-ACA-28 what the mistakes-by-theme list already shows is not repeated`() {
        val a = topic(AcademyAreaId.TACTICS, "fork", 3)
        val b = topic(AcademyAreaId.TACTICS, "pin", 2)
        assertEquals(listOf("pin"), TouchedTopics.select(listOf(a, b), alreadyListed = { it.title == "fork" }).all.map { it.title })
    }

    @Test fun `AC-ACA-28 the rule that hides a topic already listed as a mistake theme`() {
        val fork = TouchedTopic(AcademyAreaId.TACTICS, "Garfo (nó)", TopicReason.KnowledgePresented, Destination.AcademyTacticsPlay("theme:fork"), 1, themeKey = "fork")
        val names = mapOf("fork" to "Garfo")
        assertTrue(TouchedTopics.isListedAsMistakeTheme(fork, setOf("garfo"), names)) // by the Academia's name of the theme
        assertTrue(TouchedTopics.isListedAsMistakeTheme(fork.copy(themeKey = null, title = " Garfo (nó) "), setOf("garfo (nó)"), names)) // by the title
        assertTrue(!TouchedTopics.isListedAsMistakeTheme(fork, setOf("peça solta"), names))
    }

    @Test fun `AC-ACA-28 a gold opening, a finished lesson and a mastered node leave the list`() {
        val stars = StarBook().record("italiana", 1, 3).record("italiana", 2, 3)
        assertTrue(TouchedTopics.fromChapters(stars, FACTS).topics.isEmpty())
        val gold = { _: String, _: Int -> 3 }
        assertTrue(TouchedTopics.fromPlayedOpenings(played(listOf(game(), game(), game())), FACTS, gold).topics.isEmpty())
        val resume = AcademyResume("endgames", "opposition", "Oposição", "Finais")
        assertTrue(TouchedTopics.fromResume(resume, { _, id -> id == "opposition" }, 1).topics.isEmpty())
        assertEquals(1, TouchedTopics.fromResume(resume, { _, _ -> false }, 1).topics.size)
    }

    @Test fun `AC-ACA-28 chapters started and not gold are listed with what is true about them`() {
        val half = StarBook().record("italiana", 1, 3)
        assertEquals(TopicReason.ChaptersDone(1, 2), TouchedTopics.fromChapters(half, FACTS).topics.single().reason)
        val silver = StarBook().record("italiana", 1, 3).record("italiana", 2, 2)
        assertEquals(TopicReason.ChaptersNeedStars, TouchedTopics.fromChapters(silver, FACTS).topics.single().reason)
    }

    @Test fun `AC-ACA-28 the openings the player plays are listed with the history's own count`() {
        val games = listOf(game(atMs = 900), game(lost = true, atMs = 800), game(atMs = 700))
        val t = TouchedTopics.fromPlayedOpenings(played(games), FACTS, { _, _ -> 0 }).topics.single()
        assertEquals(TopicReason.PlayedInGames(3, 3), t.reason)
        assertEquals(Destination.OpeningTrain("italiana", "principal"), t.destination)
        assertEquals(900L, t.touchedAtMs)
        assertTrue(TouchedTopics.fromPlayedOpenings(played(games.take(2)), FACTS, { _, _ -> 0 }).topics.isEmpty()) // too little history
    }

    @Test fun `AC-ACA-28 a short opening with a gold medal is mastered and leaves the list, one with chapters is judged by its chapters`() {
        val short = mapOf("curta" to PackFacts("curta", "Curta", 0))
        val played = listOf(app.chesstier.academy.openings.PlayedFacts("curta", "Curta", "principal", 3, 3, 1))
        assertEquals(1, TouchedTopics.fromPlayedOpenings(played, short, { _, _ -> 0 }) { false }.topics.size)
        assertTrue(TouchedTopics.fromPlayedOpenings(played, short, { _, _ -> 0 }) { it == "curta" }.topics.isEmpty())
        // The medal of the single training says nothing about an opening that trains in chapters.
        assertEquals(1, TouchedTopics.fromPlayedOpenings(played(listOf(game(), game(), game())), FACTS, { _, _ -> 0 }) { true }.topics.size)
    }

    @Test fun `AC-ACA-28 an opening whose facts are not saved yet waits for the next open`() {
        val games = listOf(game(), game(), game())
        assertTrue(TouchedTopics.fromPlayedOpenings(played(games), emptyMap(), { _, _ -> 0 }).topics.isEmpty())
        assertEquals(1, TouchedTopics.fromPlayedOpenings(played(games), FACTS, { _, _ -> 0 }).topics.size)
    }

    @Test fun `AC-ACA-28 the areas take turns, newest first inside each`() {
        val tactics = (1..4).map { topic(AcademyAreaId.TACTICS, "t$it", 100L - it) }
        val endgames = (1..2).map { topic(AcademyAreaId.ENDGAMES, "e$it", 10L - it, Destination.AcademyArea("endgames", "e$it")) }
        val middle = topic(AcademyAreaId.MIDDLEGAME, "m1", 50, Destination.AcademyArea("middlegame", "m1"))
        val order = TouchedTopics.select(tactics + endgames + middle).all.map { it.title }
        assertEquals(listOf("t1", "m1", "e1", "t2", "e2", "t3", "t4"), order)
    }

    @Test fun `AC-ACA-28 more than six shows six and keeps the rest`() {
        val many = (1..9).map { topic(AcademyAreaId.TACTICS, "t$it", 100L - it) }
        val s = TouchedTopics.select(many)
        assertEquals(6, s.shown.size)
        assertEquals(3, s.rest.size)
        assertEquals(9, s.all.size)
        assertEquals(many.map { it.title }, s.all.map { it.title })
    }

    @Test fun `AC-ACA-28 lessons of Meio de jogo and Finais opened from the list are direct, the key keeps its shape`() {
        val all = TouchedTopics.fromKnowledge(book(*app.chesstier.knowledge.KnowledgeTree.nodes.map { at(it.id, KnowledgeState.PRESENTED) }.toTypedArray())).topics
        val lessons = all.map { it.destination }.filterIsInstance<Destination.AcademyArea>()
        assertTrue(lessons.isNotEmpty() && lessons.all { it.direct })
        val resume = TouchedTopics.fromResume(AcademyResume("middlegame", "fund-open-file", "Coluna aberta", "x"), { _, _ -> false }, 1).topics.single()
        assertEquals(Destination.AcademyArea("middlegame", "fund-open-file", direct = true), resume.destination)
        // The key round-trips, and the one without "direct" is still what the Academia and the match review use.
        assertEquals("academy-area:middlegame:fund-open-file:direct", resume.destination.key)
        assertEquals(resume.destination, Destination.fromKey(resume.destination.key))
        assertEquals(Destination.AcademyArea("middlegame", "fund-open-file"), Destination.fromKey("academy-area:middlegame:fund-open-file"))
        assertEquals(Destination.AcademyArea("endgames"), Destination.fromKey("academy-area:endgames"))
    }

    @Test fun `AC-ACA-28 back from any topic returns to Treino livre`() {
        val every = TouchedTopics.fromKnowledge(book(*app.chesstier.knowledge.KnowledgeTree.nodes.map { at(it.id, KnowledgeState.PRESENTED) }.toTypedArray())).topics +
            topic(AcademyAreaId.OPENINGS, "Italiana", 1, Destination.OpeningTrain("italiana", "pianissimo")) +
            topic(AcademyAreaId.ENDGAMES, "Oposição", 1, Destination.AcademyArea("endgames", "opposition"))
        val onTreinoLivre = app.chesstier.navigation.BackStack().push(Destination.LessonReview)
        every.forEach { assertEquals(Destination.LessonReview, onTreinoLivre.push(it.destination).pop().current, it.title) }
    }
}

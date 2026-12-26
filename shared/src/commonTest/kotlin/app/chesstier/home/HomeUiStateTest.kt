package app.chesstier.home

import app.chesstier.data.GameRecord
import app.chesstier.data.PlayerProfile
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeUiStateTest {
    private val profile = PlayerProfile(name = "  Tássio ", estimatedRating = 512)

    private fun journey(vararg floors: FloorProgress) =
        JourneyProgress(floors.toList() + List(12 - floors.size) { FloorProgress.Locked })

    private val floorTwoLesson3 = journey(FloorProgress.Won, FloorProgress.Training(2))

    @Test
    fun `legacy Jogador and blank names count as no name on the home greeting`() {
        for (name in listOf("", "   ", "Jogador", " jogador ", "JOGADOR")) {
            val state = HomeUiState.from(PlayerProfile(name = name), JourneyProgress(), null)
            assertEquals("", state.playerName, "name='$name'")
        }
        assertEquals("Tássio", HomeUiState.from(profile, JourneyProgress(), null).playerName)
        assertEquals("Jogadora", HomeUiState.from(PlayerProfile(name = "Jogadora"), JourneyProgress(), null).playerName)
    }

    @Test
    fun `fresh journey shows floor one with no lessons and everything else locked`() {
        val state = HomeUiState.from(profile, JourneyProgress(), null)
        assertEquals(1, state.tier)
        assertEquals("sarah", state.chapter.opponent.id)
        assertEquals(0, state.chapter.lessonsDone)
        assertEquals(1, state.chapter.currentLesson)
        assertFalse(state.chapter.challengeOpen)
        assertEquals(0, state.earnedCount)
        assertEquals(BadgeSlot.InPlay, state.badges[0])
        assertTrue(state.badges.drop(1).all { it == BadgeSlot.Locked })
        assertEquals(TrainingsSummary(listOf("Sarah"), inProgress = 0), state.trainings)
    }

    @Test
    fun `floor two lesson three of five with one insignia`() {
        val state = HomeUiState.from(profile, floorTwoLesson3, null)
        assertEquals("Tássio", state.playerName)
        assertEquals(512, state.elo)
        assertEquals(2, state.tier)
        assertEquals("raffi", state.chapter.opponent.id)
        assertEquals(2, state.chapter.lessonsDone)
        assertEquals(3, state.chapter.currentLesson)
        assertFalse(state.chapter.challengeOpen)
        assertEquals(1, state.earnedCount)
        assertEquals(BadgeSlot.Earned("sarah"), state.badges[0])
        assertEquals(BadgeSlot.InPlay, state.badges[1])
        assertEquals(12, state.badges.size)
        assertEquals(TrainingsSummary(listOf("Sarah", "Raffi"), inProgress = 1), state.trainings)
    }

    @Test
    fun `challenge opens only from the fourth lesson`() {
        val three = HomeUiState.from(profile, journey(FloorProgress.Won, FloorProgress.Training(3)), null)
        val four = HomeUiState.from(profile, journey(FloorProgress.Won, FloorProgress.ChallengeOpen(4)), null)
        assertFalse(three.chapter.challengeOpen)
        assertTrue(four.chapter.challengeOpen)
        val five = HomeUiState.from(profile, journey(FloorProgress.Won, FloorProgress.ChallengeOpen(5)), null)
        assertEquals(5, five.chapter.currentLesson)
    }

    @Test
    fun `all floors won stays on the last floor with every insignia`() {
        val state = HomeUiState.from(profile, JourneyProgress(List(12) { FloorProgress.Won }), null)
        assertEquals(12, state.tier)
        assertEquals(12, state.earnedCount)
        assertFalse(state.chapter.challengeOpen)
    }

    @Test
    fun `last game maps result from the player's colour and counts the moves of both sides like the move bar (AC-PAR-15)`() {
        val pgn = "[Event \"x\"]\n[Result \"0-1\"]\n\n1. e4 e5 2. Nf3 Nc6 3. Bb5 0-1"
        val win = GameRecord(result = "0-1", userColor = "black", pgn = pgn)
        assertEquals(LastGame(LastGameOutcome.Win, 5, null), HomeUiState.from(profile, JourneyProgress(), win).lastGame)
        assertEquals(LastGameOutcome.Loss, HomeUiState.from(profile, JourneyProgress(), win.copy(userColor = "white")).lastGame?.outcome)
        assertEquals(LastGameOutcome.Draw, HomeUiState.from(profile, JourneyProgress(), win.copy(result = "1/2-1/2")).lastGame?.outcome)
    }

    @Test
    fun `last game names the journey opponent when the record has one`() {
        val record = GameRecord(result = "1-0", userColor = "white", pgn = "1. e4 e5 1-0", opponentId = "raffi")
        assertEquals("Raffi", HomeUiState.from(profile, JourneyProgress(), record).lastGame?.opponentName)
        assertNull(HomeUiState.from(profile, JourneyProgress(), record.copy(opponentId = "nobody")).lastGame?.opponentName)
        assertNull(HomeUiState.from(profile, JourneyProgress(), record.copy(opponentId = null)).lastGame?.opponentName)
    }

    @Test
    fun `saved game without the opponent field still loads`() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val old = json.decodeFromString(GameRecord.serializer(), """{"id":"a","result":"1-0","userColor":"white","pgn":"1. e4 1-0"}""")
        assertNull(old.opponentId)
        val roundTrip = json.decodeFromString(GameRecord.serializer(), json.encodeToString(GameRecord.serializer(), old.copy(opponentId = "sarah")))
        assertEquals("sarah", roundTrip.opponentId)
    }

    @Test
    fun `unfinished or missing last game yields none`() {
        assertNull(HomeUiState.from(profile, JourneyProgress(), null).lastGame)
        assertNull(HomeUiState.from(profile, JourneyProgress(), GameRecord(result = "*")).lastGame)
    }

    @Test
    fun `an empty or header-only pgn counts no moves`() {
        fun moves(pgn: String) = HomeUiState.from(profile, JourneyProgress(), GameRecord(result = "1-0", pgn = pgn)).lastGame?.moves
        assertEquals(0, moves(""))
        assertEquals(0, moves("[Result \"*\"]\n\n*"))
        assertEquals(1, moves("1. e4 *"))
    }

    @Test
    fun `chapter shows lesson number and Sarah is visible from the start`() {
        val mid = HomeUiState.from(profile, JourneyProgress(), null, LessonProgress(completed = 4))
        assertEquals(5, mid.trailStop)
        assertEquals(4, mid.trailDone)
        assertTrue(mid.chapterRevealed)
        assertTrue(HomeUiState.from(profile, JourneyProgress(), null).chapterRevealed)
        val done = HomeUiState.from(profile, JourneyProgress(), null, LessonProgress(completed = TutorLessons.STOPS))
        assertEquals(TutorLessons.STOPS, done.trailStop)
        assertTrue(done.chapterRevealed)
    }

    @Test
    fun `once Sarah is beaten the next chapter is shown by name`() {
        val state = HomeUiState.from(profile, journey(FloorProgress.Won, FloorProgress.Unlocked), null)
        assertEquals(2, state.tier)
        assertTrue(state.chapterRevealed)
    }

    private val someGame = GameRecord(result = "1-0", userColor = "white", pgn = "1. e4 e5 1-0")

    @Test
    fun `fresh player sees no review, no training and no tutor card`() {
        val state = HomeUiState.from(profile, JourneyProgress(), null)
        assertFalse(state.showReview)
        assertFalse(state.showTraining)
        assertFalse(state.showTutorCard)
    }

    @Test
    fun `review appears with a saved game`() {
        assertTrue(HomeUiState.from(profile, JourneyProgress(), someGame).showReview)
    }

    @Test
    fun `training appears when a mistake is on record, even before any puzzle`() {
        assertTrue(HomeUiState.from(profile, JourneyProgress(), null, mistakesPending = 1).showTraining)
        assertFalse(HomeUiState.from(profile, JourneyProgress(), null, mistakesPending = 0).showTraining)
    }

    @Test
    fun `training appears after a puzzle is solved in the lessons`() {
        val midStop = HomeUiState.from(profile, JourneyProgress(), null, LessonProgress(completed = 0, positionsSolved = 1))
        val oneDone = HomeUiState.from(profile, JourneyProgress(), null, LessonProgress(completed = 1))
        assertTrue(midStop.showTraining)
        assertTrue(oneDone.showTraining)
    }

    private val sarah = checkNotNull(app.chesstier.journey.Roster.byId("sarah"))
    private val raffi = checkNotNull(app.chesstier.journey.Roster.byId("raffi"))
    private val sarahDone = LessonProgress(completed = TutorLessons.STOPS)

    @Test
    fun `AC-AUL-49 a new profile starts the lessons and an entered one continues with Sarah`() {
        assertEquals(LessonCta.Start, HomeUiState.from(profile, JourneyProgress(), null).lessonCta)
        assertEquals(LessonCta.Continue(sarah, 1), HomeUiState.from(profile, JourneyProgress(), null, lessonsEntered = true).lessonCta)
        assertEquals(LessonCta.Continue(sarah, 5), HomeUiState.from(profile, JourneyProgress(), null, LessonProgress(completed = 4)).lessonCta)
    }

    @Test
    fun `AC-AUL-49 the fifteen lessons done turn the main button into the tutor's challenge`() {
        assertEquals(LessonCta.Challenge(sarah), HomeUiState.from(profile, JourneyProgress(), null, sarahDone).lessonCta)
    }

    @Test
    fun `AC-AUL-49 from floor two on the main button and the chapter follow the tutor of the floor, not Sarah`() {
        val floorTwo = journey(FloorProgress.Won, FloorProgress.Unlocked)
        val fresh = HomeUiState.from(profile, floorTwo, null, sarahDone, floorTrail = LessonProgress())
        assertEquals(LessonCta.Continue(raffi, 1), fresh.lessonCta)
        assertEquals(1, fresh.trailStop)
        assertEquals(0, fresh.trailDone)
        val mid = HomeUiState.from(profile, floorTwo, null, sarahDone, floorTrail = LessonProgress(completed = 6, positionsSolved = 2))
        assertEquals(LessonCta.Continue(raffi, 7), mid.lessonCta)
        assertEquals(7, mid.trailStop)
        assertEquals(6, mid.trailDone)
        assertEquals(LessonCta.Challenge(raffi), HomeUiState.from(profile, floorTwo, null, sarahDone, floorTrail = sarahDone).lessonCta)
    }

    @Test
    fun `AC-AUL-49 a new floor keeps the tutor card and the free training on screen`() {
        // Raffi's trail is untouched, but the person practised the whole of Sarah's: nothing they had disappears.
        val state = HomeUiState.from(profile, journey(FloorProgress.Won, FloorProgress.Unlocked), null, sarahDone, floorTrail = LessonProgress())
        assertTrue(state.showTutorCard)
        assertTrue(state.showTraining)
    }

    @Test
    fun `AC-AUL-49 every floor has its own tutor on the main button`() {
        app.chesstier.journey.Roster.all.forEach { tutor ->
            val floors = List(tutor.floor - 1) { FloorProgress.Won } + FloorProgress.Unlocked + List(12 - tutor.floor) { FloorProgress.Locked }
            val state = HomeUiState.from(profile, JourneyProgress(floors), null, sarahDone, floorTrail = LessonProgress(completed = 2).takeIf { tutor.floor > 1 })
            val expected = if (tutor.floor == 1) LessonCta.Challenge(tutor) else LessonCta.Continue(tutor, 3)
            assertEquals(expected, state.lessonCta, "floor ${tutor.floor}")
        }
    }

    @Test
    fun `AC-AUL-51 with the twelve floors won the journey is done`() {
        val state = HomeUiState.from(profile, JourneyProgress(List(12) { FloorProgress.Won }), null, sarahDone, floorTrail = sarahDone)
        assertEquals(LessonCta.JourneyDone, state.lessonCta)
        assertEquals(12, state.earnedCount)
    }

    @Test
    fun `tutor card appears once the lessons were entered or progress exists`() {
        assertTrue(HomeUiState.from(profile, JourneyProgress(), null, lessonsEntered = true).showTutorCard)
        assertTrue(HomeUiState.from(profile, JourneyProgress(), null, LessonProgress(completed = 1)).showTutorCard)
    }
}

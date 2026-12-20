package app.chesstier.navigation

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LaunchTargetTest {
    @Test
    fun `home resolves to the default stack`() {
        assertEquals(BackStack(), LaunchTarget.resolve("home"))
    }

    @Test
    fun `lessons opens the Aulas tab`() {
        assertEquals(listOf("lessons-map"), LaunchTarget.resolve("lessons")?.toKeys())
    }

    @Test
    fun `lesson 1 opens Sarah's presentation video over the Aulas tab`() {
        assertEquals(listOf("lessons-map", "intro-video:sarah"), LaunchTarget.resolve("lessons/1")?.toKeys())
    }

    @Test
    fun `free play opens the Jogo livre tab`() {
        assertEquals(listOf("free-play"), LaunchTarget.resolve("free-play")?.toKeys())
    }

    @Test
    fun `academy opens the Academia tab`() {
        assertEquals(listOf("academy"), LaunchTarget.resolve("academy")?.toKeys())
    }

    @Test
    fun `academy theme opens that tactics theme session over the tactics hub`() {
        assertEquals(
            listOf("academy", "academy-tactics", "academy-tactics:theme:fork"),
            LaunchTarget.resolve("academy/fork")?.toKeys(),
        )
    }

    @Test
    fun `academy theme keys are camelCase like the Lichess ones`() {
        assertEquals(
            listOf("academy", "academy-tactics", "academy-tactics:theme:hangingPiece"),
            LaunchTarget.resolve("academy/hangingPiece")?.toKeys(),
        )
    }

    @Test
    fun `review opens free training over home`() {
        assertEquals(listOf("home", "lesson-review"), LaunchTarget.resolve("review")?.toKeys())
    }

    @Test
    fun `help opens the Ajuda e documentacao screen over home (AC-LAY-15)`() {
        assertEquals(listOf("home", "help"), LaunchTarget.resolve("help")?.toKeys())
        assertEquals(listOf("home", "help"), BackStack.fromKeys(listOf("home", "help")).toKeys())
        assertNull(LaunchTarget.resolve("help/x"))
    }

    @Test
    fun `anything unknown or malformed resolves to nothing`() {
        listOf(null, "", " ", "nope", "lessons/2", "lessons/", "academy/", "academy/a:b", "academy/fork/x", "review/1", "LESSONS")
            .forEach { assertNull(LaunchTarget.resolve(it), "target '$it'") }
    }

    @Test
    fun `a scripted target skips the welcome even on a fresh install`() {
        val fresh = BoardPreference(InMemoryKeyValueStore())
        val base = LaunchTarget.resolve("home")!!
        assertEquals(listOf("home", "welcome"), FirstRun.initialStack(base, fresh).toKeys())
        assertEquals(base, FirstRun.initialStack(base, fresh, skipWelcome = true))
    }

    private fun keys(target: String) = LaunchTarget.resolve(target)?.toKeys()

    @Test
    fun `collectibles and its boards screen`() {
        assertEquals(listOf("collectibles"), keys("collectibles"))
        assertEquals(listOf("collectibles", "tutor-boards"), keys("collectibles/boards"))
        assertEquals(listOf("collectibles", "tutor-videos"), keys("collectibles/videos"))
    }

    @Test
    fun `lessons sub-screens`() {
        // Reteste 3 #678: Primeiros passos abre a partir da lista de 15 lições; o Voltar tem de cair nela, não na torre.
        assertEquals(listOf("lessons-map", "tutor-lessons", "first-steps"), keys("lessons/first-steps"))
        assertEquals(listOf("lessons-map", "tutor-lessons"), keys("lessons/trail"))
        assertEquals(listOf("lessons-map", "tutor-trail:raffi"), keys("lessons/trail/raffi"))
    }

    @Test
    fun `trail of an unknown tutor, or of Sarah (who has her own screen), resolves to nothing`() {
        listOf("lessons/trail/nobody", "lessons/trail/sarah", "lessons/trail/raffi/x").forEach { assertNull(keys(it), it) }
    }

    @Test
    fun `free play setup and mistake review`() {
        assertEquals(listOf("free-play", "free-setup"), keys("free-play/setup"))
        assertEquals(listOf("free-play", "lesson-review"), keys("free-play/review"))
    }

    @Test
    fun `academy hubs, areas and tactics sessions`() {
        assertEquals(listOf("academy", "academy-tactics"), keys("academy/tactics"))
        assertEquals(listOf("academy", "academy-openings"), keys("academy/openings"))
        assertEquals(listOf("academy", "academy-area:middlegame"), keys("academy/area/middlegame"))
        assertEquals(listOf("academy", "academy-area:endgames"), keys("academy/area/endgames"))
        assertEquals(listOf("academy", "academy-tactics", "academy-tactics:daily"), keys("academy/daily"))
        assertEquals(listOf("academy", "academy-tactics", "academy-tactics:cycle"), keys("academy/cycle"))
    }

    @Test
    fun `reserved academy words are never read as a theme key`() {
        listOf("academy/area", "academy/area/nope", "academy/area/tactics", "academy/area/openings", "academy/area/")
            .forEach { assertNull(keys(it), it) }
    }

    @Test
    fun `no tactics theme of the catalog collides with a reserved word`() {
        val reserved = setOf("tactics", "openings", "area", "daily", "cycle")
        val themes = app.chesstier.academy.tactics.TacticsCatalog.themes.map { it.key }
        assertEquals(emptySet(), themes.toSet() intersect reserved)
    }

    @Test
    fun `puzzle and lesson targets open the puzzle stop straight in`() {
        assertEquals(listOf("lessons-map", "play-lesson:3"), LaunchTarget.resolve("puzzle/3")?.toKeys())
        assertEquals(listOf("lessons-map", "play-lesson:8"), LaunchTarget.resolve("lesson/8")?.toKeys())
        assertNull(LaunchTarget.resolve("puzzle/9"))
        assertNull(LaunchTarget.resolve("puzzle/0"))
        assertNull(LaunchTarget.resolve("puzzle/16"))
        assertNull(LaunchTarget.resolve("puzzle/x"))
    }

    @Test
    fun `lesson match accepts only game stops and carries its action`() {
        assertEquals(listOf("lessons-map"), LaunchTarget.resolve("lesson-match/11")?.toKeys())
        assertEquals(LaunchAction.StartTrailMatch(11), LaunchTarget.action("lesson-match/11"))
        assertNull(LaunchTarget.resolve("lesson-match/3"))
        assertNull(LaunchTarget.action("lesson-match/3"))
    }

    @Test
    fun `review last opens home and asks for the last review`() {
        assertEquals(BackStack(), LaunchTarget.resolve("review/last"))
        assertEquals(LaunchAction.OpenLastReview, LaunchTarget.action("review/last"))
        assertEquals(listOf("home", "lesson-review"), LaunchTarget.resolve("review")?.toKeys())
    }

    @Test
    fun `free match needs a setup for its action`() {
        val setup = app.chesstier.qa.debugFreeMatch(mapOf("elo" to "900", "color" to "black"))!!
        assertEquals(listOf("free-play"), LaunchTarget.resolve("free-match")?.toKeys())
        assertEquals(LaunchAction.StartFreeMatch(setup), LaunchTarget.action("free-match", setup))
        assertNull(LaunchTarget.action("free-match"))
        assertNull(LaunchTarget.action("lessons"))
    }

    // AC-LAY-01: `free-match?fala=` leva a fala forçada junto da partida; só vale no free-match.
    @Test
    fun `free match carries the forced speech`() {
        val setup = app.chesstier.qa.debugFreeMatch(emptyMap())!!
        val long = app.chesstier.qa.DebugFreeSpeech.LONG
        assertEquals(LaunchAction.StartFreeMatch(setup, long), LaunchTarget.action("free-match", setup, speech = long))
        assertNull(LaunchTarget.action("lessons", setup, speech = long))
    }

    @Test
    fun `solve asks to play the puzzle only on puzzle stops`() {
        assertEquals(LaunchAction.SolvePuzzle, LaunchTarget.action("puzzle/1", solve = true))
        assertEquals(LaunchAction.SolvePuzzle, LaunchTarget.action("lesson/3", solve = true))
        // AC-VOZ-05: `solve=1&fala=longa` também diz uma fala longa conhecida depois de resolver.
        assertEquals(LaunchAction.SolvePuzzleLongSpeech, LaunchTarget.action("puzzle/1", solve = true, speech = app.chesstier.qa.DebugFreeSpeech.LONG))
        assertNull(LaunchTarget.action("puzzle/1"))
        assertNull(LaunchTarget.action("puzzle/9", solve = true))
        assertNull(LaunchTarget.action("lessons", solve = true))
        assertEquals(LaunchAction.StartTrailMatch(11), LaunchTarget.action("lesson-match/11", solve = true))
    }

    // AC-LAY-01 (QA #782): `lessons/trail?scroll=top|bottom` abre a lista de 15 lições numa ponta; só vale em `lessons/trail`.
    @Test
    fun `scroll asks the lessons list to open at an end, only on lessons trail`() {
        val top = app.chesstier.qa.DebugListScroll.TOP
        val bottom = app.chesstier.qa.DebugListScroll.BOTTOM
        assertEquals(LaunchAction.ScrollLessons(top), LaunchTarget.action("lessons/trail", scroll = top))
        assertEquals(LaunchAction.ScrollLessons(bottom), LaunchTarget.action("lessons/trail", scroll = bottom))
        assertNull(LaunchTarget.action("lessons/trail"))
        assertNull(LaunchTarget.action("lessons", scroll = top))
        assertNull(LaunchTarget.action("home", scroll = top))
        assertEquals(top, app.chesstier.qa.DebugListScroll.parse(mapOf("scroll" to "top")).getOrThrow())
        assertEquals(bottom, app.chesstier.qa.DebugListScroll.parse(mapOf("scroll" to "bottom")).getOrThrow())
        assertNull(app.chesstier.qa.DebugListScroll.parse(emptyMap()).getOrThrow())
        assertEquals(true, app.chesstier.qa.DebugListScroll.parse(mapOf("scroll" to "meio")).isFailure)
    }

    /** AC-DEV-03: `lesson-match/<N>?fen=` joga a partida da lição a partir da posição pedida (QA prova a troca em vantagem). */
    @Test
    fun `lesson match carries an optional start fen and refuses a bad one`() {
        val fen = "6k1/8/8/8/8/8/3q4/R3K2R w - - 0 1"
        assertEquals(LaunchAction.StartTrailMatch(11, fen), LaunchTarget.action("lesson-match/11", fen = fen))
        assertEquals(LaunchAction.StartTrailMatch(11), LaunchTarget.action("lesson-match/11", fen = null))
        assertNull(LaunchTarget.action("lesson-match/11", fen = "isto não é fen"))
        assertNull(LaunchTarget.action("lesson-match/3", fen = fen)) // lição de quebra-cabeça continua recusada
        assertNull(LaunchTarget.action("free-match", fen = fen)) // free-match tem o fen dentro do setup
    }

    /** AC-DEV-03: `fen=startpos` abre a partida da lição desde a posição inicial (QA prova "Desenvolver as peças" numa partida normal, #706). */
    @Test
    fun `lesson match accepts startpos as the initial position`() {
        val start = app.chesstier.chess.ChessGame.STARTING_FEN
        listOf(9, 11, 13, 15).forEach {
            assertEquals(LaunchAction.StartTrailMatch(it, start), LaunchTarget.action("lesson-match/$it", fen = "startpos"), "lesson-match/$it")
        }
        assertEquals(LaunchAction.StartTrailMatch(11, start), LaunchTarget.action("lesson-match/11", fen = start)) // o FEN inicial por extenso é o mesmo
        assertNull(LaunchTarget.action("lesson-match/3", fen = "startpos")) // quebra-cabeça continua recusado
        assertNull(LaunchTarget.action("lesson-match/11", fen = "startpos2"))
    }

    @Test fun `AC-TRE-19 today opens the Treino de hoje over the Início and restores from its key`() {
        assertEquals(listOf("home", "today-workout"), LaunchTarget.resolve("today")?.toKeys())
        assertEquals(null, LaunchTarget.resolve("today/x"))
        assertEquals(Destination.TodayWorkout, Destination.fromKey("today-workout"))
        assertEquals(Destination.TodayReview, Destination.fromKey("today-review"))
    }
}

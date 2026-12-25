package app.chesstier.qa

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.EngineKind
import app.chesstier.game.AnimationSpeed
import app.chesstier.game.AnimationSpeedPreference
import app.chesstier.game.FreeMatchColor
import app.chesstier.journey.FloorProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.KnowledgeTree
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DebugSeedTest {
    @Test
    fun `parses every key`() {
        val seed = DebugSeed.parse(mapOf(
            "name" to "Ana", "coach" to "sarah", "elo" to "900", "games" to "7",
            "firstSteps" to "1", "completed" to "10", "anim" to "fast", "lastGame" to "true",
        ))
        assertEquals(DebugSeed("Ana", "sarah", 900, 7, true, 10, AnimationSpeed.FAST, true), seed)
    }

    @Test
    fun `no parameter is an empty seed`() {
        assertTrue(DebugSeed.parse(emptyMap())!!.isEmpty)
    }

    @Test
    fun `an invalid value rejects the whole seed`() {
        listOf(
            mapOf("elo" to "abc"), mapOf("elo" to "9999"), mapOf("completed" to "16"), mapOf("completed" to "-1"),
            mapOf("firstSteps" to "maybe"), mapOf("anim" to "warp"), mapOf("coach" to "Sarah Raffi"),
        ).forEach { assertNull(DebugSeed.parse(it), it.toString()) }
    }

    @Test
    fun `apply writes what the app reads`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed("Ana", "sarah", 900, 7, completed = 10, animation = AnimationSpeed.SLOW, lastGame = true).apply(store)
        val repo = LocalProgressRepository(store)
        val profile = repo.getProfile()
        assertEquals(listOf("Ana", "sarah", 900, 7), listOf(profile.name, profile.coachId, profile.estimatedRating, profile.gamesPlayed))
        val progress = repo.getLessonProgress("sarah")
        assertEquals(10, progress.completed)
        assertTrue(progress.firstStepsDone)
        assertEquals(AnimationSpeed.SLOW, AnimationSpeedPreference(store).selected)
        assertEquals("debug-seed-game", repo.recentGames(1).single().id)
        assertEquals(7, profile.gamesPlayed) // the sample game does not count for the rating
    }

    // Gate v8 (AC-VOZ-16): o atalho free-play/setup?coach=sarah&firstSteps=1&games=4 não apresentava a Sarah (completed=0, vídeo não visto),
    // então a sheet "Contra quem você joga?" não a oferecia. `presented=sarah` marca o vídeo visto, sem mexer na regra de produto.
    @Test
    fun `presented marks the tutor as presented while firstSteps and coach alone do not_ACVOZ16`() = runTest {
        suspend fun presentedAfter(params: Map<String, String>): Boolean {
            val store = InMemoryKeyValueStore()
            DebugSeed.parse(params)!!.apply(store)
            val repo = LocalProgressRepository(store)
            return app.chesstier.lessons.TutorPresentation.presented(
                "sarah", setOf("sarah").filter { repo.introVideoSeen(it) }.toSet(),
                app.chesstier.lessons.LessonsProgress(mapOf("sarah" to repo.getLessonProgress("sarah"))),
            )
        }
        val base = mapOf("coach" to "sarah", "firstSteps" to "1", "games" to "4", "elo" to "800")
        assertFalse(presentedAfter(base))
        assertTrue(presentedAfter(base + ("presented" to "sarah")))
        assertNull(DebugSeed.parse(base + ("presented" to "Sarah Raffi")))
    }

    @Test
    fun `first steps alone unlocks lesson 1 and leaves the rest`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed(firstSteps = true).apply(store)
        val repo = LocalProgressRepository(store)
        assertTrue(repo.getLessonProgress("sarah").firstSteps)
        assertEquals(0, repo.getLessonProgress("sarah").completed)
        assertFalse(repo.recentGames(1).isNotEmpty())
    }

    // #685 (AC-JOG-07, AC-VOZ-12): `elo` é o da semente E o do oponente; sem `oelo` não há como pôr a Sarah (andar 1, Elo 0..400)
    // em cena numa partida livre contra um oponente de Elo 800 (o `elo=800` levava ao andar da Carol).
    @Test
    fun `free match opponent elo has its own key so the floor can put sarah on scene`() = runTest {
        val params = mapOf("coach" to "sarah", "floor" to "1", "oelo" to "800")
        assertEquals(800, debugFreeMatch(params)!!.elo)
        assertEquals(700, debugFreeMatch(mapOf("elo" to "900", "oelo" to "700"))!!.elo)
        assertEquals(900, debugFreeMatch(mapOf("elo" to "900"))!!.elo) // sem oelo, o `elo` de sempre
        assertNull(debugFreeMatch(mapOf("oelo" to "abc")))
        val store = InMemoryKeyValueStore()
        DebugSeed.parse(params.filterKeys { it in DebugSeed.KEYS })!!.apply(store)
        assertEquals("sarah", LocalProgressRepository(store).getProfile().coachId)
        val journey = LocalProgressRepository(store).getJourney()
        assertEquals(1, journey.currentFloor)
        assertNull(DebugSeed.parse(mapOf("floor" to "1", "elo" to "800"))) // a semente que mente continua recusada
    }

    @Test
    fun `free match defaults and validation`() {
        val setup = debugFreeMatch(emptyMap())!!
        assertEquals(listOf(EngineKind.HUMAN_MAIA, 1200, FreeMatchColor.WHITE, null), listOf(setup.engine, setup.elo, setup.color, setup.startFen))
        val fen = "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1"
        assertEquals(fen, debugFreeMatch(mapOf("fen" to fen))!!.startFen)
        assertNull(debugFreeMatch(mapOf("fen" to "not a fen")))
        assertNull(debugFreeMatch(mapOf("color" to "green")))
        assertNull(debugFreeMatch(mapOf("elo" to "-5")))
    }

    /** Lote 5 (#759), QA do PR #766: `moves=` prova uma abertura sem a Maia (AC-JOG-07: o atalho entra na partida livre). */
    @Test
    fun `free match moves list takes san or uci, and any illegal move refuses the launch`() {
        assertEquals(listOf("d2d4", "d7d5", "c1f4"), debugFreeMatch(mapOf("moves" to "d4,d5,Bf4"))!!.script)
        assertEquals(listOf("e2e4", "e7e5", "g1f3"), debugFreeMatch(mapOf("moves" to "e2e4,e5,Nf3"))!!.script)
        assertEquals(emptyList(), debugFreeMatch(emptyMap())!!.script)
        assertNull(debugFreeMatch(mapOf("moves" to "d4,d5,Bf5"))) // c1 bishop cannot reach f5
        assertNull(debugFreeMatch(mapOf("moves" to "")))
        assertNull(debugFreeMatch(mapOf("moves" to "d4,zz")))
    }

    // AC-JOG-13 (#792), gate v7: `tutor=` põe o tutor já escolhido na partida livre (o mesmo FreeMatchSetup da sheet): Stockfish e o Elo fixo dele.
    @Test
    fun `free match tutor param picks the opponent like the sheet does, and an unknown tutor refuses the launch`() {
        val sarah = debugFreeMatch(mapOf("tutor" to "sarah", "moves" to "e4,e5,Nc3"))!!
        assertEquals("sarah", sarah.tutorId)
        assertEquals(app.chesstier.engine.EngineKind.STOCKFISH, sarah.engine)
        assertEquals(app.chesstier.game.freeTutorElo("sarah"), sarah.elo)
        assertEquals(800, debugFreeMatch(mapOf("tutor" to "sarah", "oelo" to "800"))!!.elo)
        assertNull(debugFreeMatch(emptyMap())!!.tutorId) // sem `tutor`, o motor sem tutor (AC-JOG-12)
        assertNull(debugFreeMatch(mapOf("tutor" to "ninguem")))
    }

    @Test
    fun `scripted engine answers from the script and only then wakes the real engine`() = runTest {
        val real = object : app.chesstier.engine.ChessEngine {
            var started = 0
            override suspend fun start(settings: app.chesstier.engine.EngineSettings) { started++ }
            override suspend fun stop() {}
            override suspend fun bestMove(game: app.chesstier.chess.ChessGame) = app.chesstier.chess.Move("a2", "a3")
            override suspend fun analyse(game: app.chesstier.chess.ChessGame, depth: Int) = app.chesstier.engine.EngineAnalysis(null, emptyList())
        }
        val engine = ScriptedEngine(real, listOf("d2d4", "d7d5", "c1f4"), null)
        engine.start(app.chesstier.engine.EngineSettings())
        val g = app.chesstier.chess.ChessGame()
        g.applyMove(app.chesstier.chess.Move("d2", "d4"))
        assertEquals("d7d5", engine.bestMove(g).uci())
        assertEquals(0, real.started)
        g.applyMove(app.chesstier.chess.Move("d7", "d5")); g.applyMove(app.chesstier.chess.Move("c1", "f4")); g.applyMove(app.chesstier.chess.Move("a7", "a6"))
        assertEquals("a2a3", engine.bestMove(g).uci()) // fora do roteiro: a engine de verdade assume
        assertEquals(1, real.started)
    }

    /** QA #678: `elo=1500` showed 400 (clamped to Sarah's band) and `coach=carol` showed Sarah (the floor character). */
    @Test
    fun `an elo seed shows that elo on the home meter, on the floor whose band holds it`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed.parse(mapOf("elo" to "1500", "coach" to "carol", "games" to "4"))!!.apply(store)
        val f = app.chesstier.TrainingFacade(
            board = app.chesstier.board.MockChessnutBoard(), progress = LocalProgressRepository(store), random = kotlin.random.Random(1),
        ).also { it.initialize() }
        val journey = f.journey.value
        assertEquals(1500, app.chesstier.journey.EloRules.meter(f.profile.value.estimatedRating, journey).elo)
        assertEquals("vitor", app.chesstier.journey.Roster.forFloor(journey.currentFloor)!!.id)
        // The chosen coach and the games survive the facade start; the character on screen is the floor's, the coach is the profile's.
        assertEquals("carol", f.profile.value.coachId)
        assertEquals(4, f.profile.value.gamesPlayed)
    }

    @Test
    fun `elo without a floor picks the band and the edges land on the next floor`() {
        assertEquals(1, DebugSeed.floorForElo(0))
        assertEquals(1, DebugSeed.floorForElo(399))
        assertEquals(2, DebugSeed.floorForElo(400))
        assertEquals(6, DebugSeed.floorForElo(1500))
        assertEquals(12, DebugSeed.floorForElo(3000))
    }

    @Test
    fun `floor seeds the journey and rejects an elo outside its band`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed.parse(mapOf("floor" to "3"))!!.apply(store)
        assertEquals(3, LocalProgressRepository(store).getJourney().currentFloor)
        assertNull(DebugSeed.parse(mapOf("floor" to "3", "elo" to "400")))
        assertNull(DebugSeed.parse(mapOf("floor" to "13")))
        assertEquals(3, DebugSeed.parse(mapOf("floor" to "3", "elo" to "900"))!!.floor)
    }

    @Test
    fun `games above zero is what hides the first-match dialog`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed.parse(mapOf("games" to "4"))!!.apply(store)
        assertTrue(LocalProgressRepository(store).getProfile().gamesPlayed > 0)
    }

    // AC-DEV-03: mastered=<ids> semeia conceitos dominados (achado do QA do #697).
    @Test
    fun `mastered seeds the listed knowledge nodes as mastered_ACDEV03`() = runTest {
        val store = InMemoryKeyValueStore()
        val seed = DebugSeed.parse(mapOf("mastered" to "pecas-soltas,garfo"))!!
        assertEquals(listOf("pecas-soltas", "garfo"), seed.mastered)
        seed.apply(store)
        val book = LocalProgressRepository(store).getKnowledge()
        assertEquals(KnowledgeState.MASTERED, book.state("pecas-soltas"))
        assertEquals(KnowledgeState.MASTERED, book.state("garfo"))
        assertEquals(KnowledgeState.LOCKED, book.state("trocas"))
        assertTrue(book.isAvailable(KnowledgeTree.byId("trocas")!!)) // o dependente fica disponível
    }

    @Test
    fun `an unknown mastered id rejects the whole seed_ACDEV03`() {
        assertNull(DebugSeed.parse(mapOf("mastered" to "pecas-soltas,nao-existe", "elo" to "900")))
        assertNull(DebugSeed.parse(mapOf("mastered" to "")))
        assertTrue("mastered" in DebugSeed.KEYS)
    }

    // AC-LAY-01: `fala=longa|ensino` do free-match; valor desconhecido recusa a abertura em vez de ser ignorado.
    @Test
    fun `fala picks the forced speech and refuses unknown values`() {
        assertEquals(null, DebugFreeSpeech.parse(emptyMap()).getOrThrow())
        assertEquals(DebugFreeSpeech.LONG, DebugFreeSpeech.parse(mapOf("fala" to "longa")).getOrThrow())
        assertEquals(DebugFreeSpeech.TEACHING, DebugFreeSpeech.parse(mapOf("fala" to "ensino")).getOrThrow())
        assertEquals(DebugFreeSpeech.SEQUENCE, DebugFreeSpeech.parse(mapOf("fala" to "sequencia")).getOrThrow()) // AC-VOZ-13
        assertEquals(DebugFreeSpeech.SEVERE_MISTAKE, DebugFreeSpeech.parse(mapOf("fala" to "erro-grave")).getOrThrow()) // AC-VOZ-13
        assertTrue(DebugFreeSpeech.parse(mapOf("fala" to "curta")).isFailure)
    }

    /** #844 (QA do Raffi, AC-TUT-12): a semente `floor=2` abre o andar 2 sem apresentar o Raffi: é o estado da 1ª visita (banner). */
    @Test
    fun `floor 2 seed is the first visit of Raffi, not presented`() = runTest {
        val store = InMemoryKeyValueStore()
        DebugSeed.parse(mapOf("floor" to "2", "elo" to "500", "completed" to "15", "games" to "4"))!!.apply(store)
        val repo = LocalProgressRepository(store)
        assertEquals(listOf(FloorProgress.Won, FloorProgress.Unlocked), repo.getJourney().floors.take(2))
        assertEquals(500, repo.getProfile().estimatedRating)
        assertFalse(repo.introVideoSeen("raffi"))
        assertEquals(0, repo.getLessonProgress("raffi").completed)
        DebugSeed.parse(mapOf("floor" to "2", "presented" to "raffi"))!!.apply(store)
        assertTrue(LocalProgressRepository(store).introVideoSeen("raffi"))
    }
}

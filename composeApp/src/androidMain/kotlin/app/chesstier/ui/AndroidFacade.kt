package app.chesstier.ui

import app.chesstier.assets.TrainingPackLibrary
import app.chesstier.assets.androidAssetStore
import app.chesstier.assets.androidTrainingPackRepository
import app.chesstier.academy.training.BundledTrainingPacks
import app.chesstier.assets.androidHeavyGate
import kotlin.random.Random
import app.chesstier.data.SessionRepository
import android.content.Context
import app.chesstier.TrainingFacade
import app.chesstier.board.AndroidChessnutBoard
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.SharedPreferencesStore
import app.chesstier.engine.Lc0Runtime
import app.chesstier.engine.NativeChessEngine
import app.chesstier.speech.ReadPacing
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.pack.AndroidAudioPlayer
import app.chesstier.BuildConfig
import app.chesstier.speech.pack.AssetVoicePackSeed
import app.chesstier.speech.pack.FileVoicePackStore
import app.chesstier.speech.pack.SeededVoicePackStore
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.SARAH_VOICE_VERSION
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.defaultVoicePackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

object AndroidBoardRegistry {
    var context: Context? = null

    @Volatile
    private var facade: TrainingFacade? = null

    /** Um único facade por processo: sobrevive à recriação da Activity (tema, idioma…). */
    fun facade(): TrainingFacade = facade ?: synchronized(this) {
        facade ?: createDefaultFacade().also { facade = it }
    }

    /** Solta o facade atual (chamado quando o app é realmente fechado). */
    fun release(): TrainingFacade? = synchronized(this) {
        facade.also { facade = null }
    }
}

actual fun createDefaultFacade(): TrainingFacade {
    val context = AndroidBoardRegistry.context
        ?: error("Contexto Android ausente")
    val app = context.applicationContext
    Lc0Runtime.context = app
    // VOICE_BASE_URL vazio (build sem -PvoiceBaseUrl): sem pacote. A Sarah nunca usa o TTS do sistema (#612):
    // sem áudio ou sem rede, ela fica só em texto; os outros tutores também (AC-VOZ-17: não há TTS).
    val voiceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val heavyGate = androidHeavyGate(app)
    val voicePack = VoicePackRepository(
        config = VoicePackConfig(baseUrl = BuildConfig.VOICE_BASE_URL, voiceVersions = mapOf("sarah" to SARAH_VOICE_VERSION), packCoaches = setOf("sarah")),
        source = defaultVoicePackSource(),
        store = SeededVoicePackStore(FileVoicePackStore(File(app.filesDir, "voicepack")), AssetVoicePackSeed(app.assets)), // pacote inicial no APK: as primeiras falas nunca dependem de rede
        scope = voiceScope,
        heavyAllowed = { heavyGate.allowed },
    )
    return TrainingFacade(
        board = AndroidChessnutBoard(app),
        engine = NativeChessEngine(),
        progress = LocalProgressRepository(SharedPreferencesStore(app)),
        speech = SpeechQueue(PackSpeechEngine(voicePack, AndroidAudioPlayer(app), voiceScope), pacing = ReadPacing.READING),
        voicePack = voicePack,
        sessions = SessionRepository(SharedPreferencesStore(app)),
        writer = createDefaultCoachWriter(Random.Default),
        random = Random.Default,
        puzzleBankLoader = createPuzzleBankLoader(),
        lessonPacks = ::readLessonPack,
        boardStore = SharedPreferencesStore(app),
        assets = androidAssetStore(app),
        trainingPacks = TrainingPackLibrary(androidTrainingPackRepository(app, BundledTrainingPacks), BundledTrainingPacks),
        visualPause = true,
    )
}

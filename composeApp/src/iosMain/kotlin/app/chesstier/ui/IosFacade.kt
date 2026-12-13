package app.chesstier.ui

import kotlin.random.Random
import app.chesstier.data.SessionRepository
import app.chesstier.TrainingFacade
import app.chesstier.assets.iosAssetStore
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.UserDefaultsStore
import app.chesstier.speech.ReadPacing
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.pack.IosAudioPlayer
import app.chesstier.speech.pack.IosVoicePackStore
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.iosVoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.defaultVoicePackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

actual fun createDefaultFacade(): TrainingFacade {
    // #922: o pacote da Sarah vem da R2 (antes o baseUrl vazio deixava o app sem voz); #921: o vídeo vem do asset store.
    val voicePack = VoicePackRepository(
        config = iosVoicePackConfig(),
        source = defaultVoicePackSource(),
        store = IosVoicePackStore(),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    )
    return TrainingFacade(
        board = MockChessnutBoard(),
        progress = LocalProgressRepository(UserDefaultsStore()),
        speech = SpeechQueue(PackSpeechEngine(voicePack, IosAudioPlayer()), pacing = ReadPacing.READING),
        voicePack = voicePack,
        sessions = SessionRepository(UserDefaultsStore()),
        writer = createDefaultCoachWriter(Random.Default),
        random = Random.Default,
        puzzleBankLoader = createPuzzleBankLoader(),
        lessonPacks = ::readLessonPack,
        boardStore = UserDefaultsStore(),
        assets = iosAssetStore(),
        visualPause = true,
    )
}

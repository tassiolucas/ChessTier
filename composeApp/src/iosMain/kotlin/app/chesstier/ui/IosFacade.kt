package app.chesstier.ui

import kotlin.random.Random
import app.chesstier.data.SessionRepository
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.UserDefaultsStore
import app.chesstier.speech.IosSpeechEngine
import app.chesstier.speech.ReadPacing
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.pack.IosAudioPlayer
import app.chesstier.speech.pack.IosVoicePackStore
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.SARAH_VOICE_VERSION
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.defaultVoicePackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

actual fun createDefaultFacade(): TrainingFacade {
    // baseUrl vazio até a #93 publicar o pacote: nada muda, o coach fala só pelo TTS.
    val voicePack = VoicePackRepository(
        config = VoicePackConfig(voiceVersions = mapOf("sarah" to SARAH_VOICE_VERSION), ttsFreeCoaches = setOf("sarah")), // a Sarah nunca usa o TTS (#643)
        source = defaultVoicePackSource(),
        store = IosVoicePackStore(),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    )
    return TrainingFacade(
        board = MockChessnutBoard(),
        progress = LocalProgressRepository(UserDefaultsStore()),
        speech = SpeechQueue(PackSpeechEngine(IosSpeechEngine(), voicePack, IosAudioPlayer()), pacing = ReadPacing.READING),
        voicePack = voicePack,
        sessions = SessionRepository(UserDefaultsStore()),
        writer = createDefaultCoachWriter(Random.Default),
        random = Random.Default,
        puzzleBankLoader = createPuzzleBankLoader(),
        lessonPacks = ::readLessonPack,
        boardStore = UserDefaultsStore(),
        visualPause = true,
    )
}

package app.chesstier.ui

import app.chesstier.data.SessionRepository
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.UserDefaultsStore
import app.chesstier.speech.IosSpeechEngine
import app.chesstier.speech.SpeechQueue

actual fun createDefaultFacade(): TrainingFacade =
    TrainingFacade(
        board = MockChessnutBoard(),
        progress = LocalProgressRepository(UserDefaultsStore()),
        speech = SpeechQueue(IosSpeechEngine()),
        sessions = SessionRepository(UserDefaultsStore()),
        writer = createDefaultCoachWriter(),
    )

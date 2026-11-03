package app.chesstier.ui

import app.chesstier.data.SessionRepository
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.UserDefaultsStore

actual fun createDefaultFacade(): TrainingFacade =
    TrainingFacade(
        board = MockChessnutBoard(),
        progress = LocalProgressRepository(UserDefaultsStore()),
        sessions = SessionRepository(UserDefaultsStore()),
        writer = createDefaultCoachWriter(),
    )

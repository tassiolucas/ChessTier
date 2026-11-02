package app.chesster.ui

import app.chesster.TrainingFacade
import app.chesster.board.MockChessnutBoard
import app.chesster.data.LocalProgressRepository
import app.chesster.data.UserDefaultsStore

actual fun createDefaultFacade(): TrainingFacade =
    TrainingFacade(
        board = MockChessnutBoard(),
        progress = LocalProgressRepository(UserDefaultsStore()),
    )

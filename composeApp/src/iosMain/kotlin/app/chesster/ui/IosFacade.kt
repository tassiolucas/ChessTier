package app.chesster.ui

import app.chesster.TrainingFacade
import app.chesster.board.MockChessnutBoard

actual fun createDefaultFacade(): TrainingFacade =
    TrainingFacade(board = MockChessnutBoard())

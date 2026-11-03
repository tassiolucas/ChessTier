package app.chesstier.ui

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard

actual fun createDefaultFacade(): TrainingFacade = TrainingFacade(board = MockChessnutBoard(), writer = createDefaultCoachWriter())

package app.chesster.ui

import android.content.Context
import app.chesster.TrainingFacade
import app.chesster.board.AndroidChessnutBoard
import app.chesster.engine.Lc0Runtime
import app.chesster.engine.NativeChessEngine

object AndroidBoardRegistry {
    var context: Context? = null
}

actual fun createDefaultFacade(): TrainingFacade {
    val context = AndroidBoardRegistry.context
        ?: error("Contexto Android ausente")
    Lc0Runtime.context = context.applicationContext
    return TrainingFacade(
        board = AndroidChessnutBoard(context.applicationContext),
        engine = NativeChessEngine(),
    )
}

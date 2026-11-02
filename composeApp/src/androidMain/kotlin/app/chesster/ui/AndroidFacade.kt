package app.chesster.ui

import android.content.Context
import app.chesster.TrainingFacade
import app.chesster.board.AndroidChessnutBoard
import app.chesster.data.LocalProgressRepository
import app.chesster.data.SharedPreferencesStore
import app.chesster.engine.Lc0Runtime
import app.chesster.engine.NativeChessEngine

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
    return TrainingFacade(
        board = AndroidChessnutBoard(app),
        engine = NativeChessEngine(),
        progress = LocalProgressRepository(SharedPreferencesStore(app)),
    )
}

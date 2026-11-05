package app.chesstier.ui

import kotlin.random.Random
import app.chesstier.data.SessionRepository
import android.content.Context
import app.chesstier.TrainingFacade
import app.chesstier.board.AndroidChessnutBoard
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.SharedPreferencesStore
import app.chesstier.engine.Lc0Runtime
import app.chesstier.engine.NativeChessEngine
import app.chesstier.speech.AndroidSpeechEngine
import app.chesstier.speech.SpeechQueue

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
        speech = SpeechQueue(AndroidSpeechEngine(app)),
        sessions = SessionRepository(SharedPreferencesStore(app)),
        writer = createDefaultCoachWriter(Random.Default),
        random = Random.Default,
    )
}

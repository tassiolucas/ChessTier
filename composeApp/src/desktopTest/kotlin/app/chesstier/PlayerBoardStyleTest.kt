package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.CommonBoards
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalChessStyle
import app.chesstier.ui.ProvidePlayerBoard
import app.chesstier.ui.rememberBoardStyle
import kotlin.test.Test
import kotlin.test.assertEquals

/** The ambient board (Academia, ficha, free play, review) is the player's, never the tutor's (#346). */
class PlayerBoardStyleTest {
    @Test
    fun ambientBoardIsThePlayersChoiceNotTheTutors() {
        val preference = BoardPreference(InMemoryKeyValueStore()).also { it.select(CommonBoardSet.CELTIC) }
        var ambient: String? = null
        var expected: String? = null
        val scene = ImageComposeScene(400, 400, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) {
                expected = rememberBoardStyle(CommonBoards.of(CommonBoardSet.CELTIC), night = false).id
                ProvidePlayerBoard(preference) { ambient = LocalChessStyle.current.id }
            }
        }
        scene.render(0).close()
        scene.close()
        assertEquals(expected, ambient)
    }

    @Test
    fun changingTheBoardWhileOnScreenRestylesTheAmbientBoard() {
        val preference = BoardPreference(InMemoryKeyValueStore()).also { it.select(CommonBoardSet.CELTIC) }
        var ambient: String? = null
        val scene = ImageComposeScene(400, 400, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) {
                ProvidePlayerBoard(preference) { ambient = LocalChessStyle.current.id }
            }
        }
        scene.render(0).close()
        preference.select(CommonBoardSet.CLASSICO)
        // The flow is collected on another dispatcher: give it frames to deliver the change.
        val wanted = styleIdOf(CommonBoardSet.CLASSICO)
        var frame = 1L
        while (ambient != wanted && frame <= 200) {
            Thread.sleep(10)
            scene.render(frame++ * 16_000_000).close()
        }
        scene.close()
        assertEquals(styleIdOf(CommonBoardSet.CLASSICO), ambient)
    }

    private fun styleIdOf(set: CommonBoardSet): String {
        var id = ""
        val scene = ImageComposeScene(400, 400, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = false) { id = rememberBoardStyle(CommonBoards.of(set), night = false).id }
        }
        scene.render(0).close()
        scene.close()
        return id
    }
}

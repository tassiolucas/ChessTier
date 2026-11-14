package app.chesstier.match

import app.chesstier.resources.Res
import app.chesstier.resources.match_menu_tab_coach
import app.chesstier.resources.match_menu_tab_game
import app.chesstier.resources.allStringResources
import app.chesstier.ui.gameMenuTabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The game menu must not list a setting that changes nothing (#137). */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class GameMenuTabsTest {
    @Test
    fun menuListsOnlyGameAndCoachTabs() {
        assertEquals(listOf(Res.string.match_menu_tab_game, Res.string.match_menu_tab_coach), gameMenuTabs())
    }

    @Test
    fun boardStyleEntryIsGone() {
        assertFalse("match_menu_tab_visual" in Res.allStringResources)
        assertFalse("match_menu_board_title" in Res.allStringResources)
    }
}

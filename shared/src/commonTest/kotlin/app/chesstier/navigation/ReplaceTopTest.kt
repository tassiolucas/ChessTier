package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class ReplaceTopTest {
    @Test
    fun replaceTopAtTheRootJustPushes() {
        val stack = BackStack().replaceTop(Destination.Training("sarah"))
        assertEquals(Destination.Training("sarah"), stack.current)
        assertEquals(BackStack().current, stack.pop().current)
    }

    @Test
    fun replaceTopKeepsTheScreensBelow() {
        val stack = BackStack().push(Destination.Lessons).push(Destination.Intro("sarah")).replaceTop(Destination.Match("sarah"))
        assertEquals(listOf("home", "lessons", "match:sarah"), stack.toKeys())
    }

    @Test
    fun trainingAndIntroKeysSurviveSavedStateTogether() {
        val stack = BackStack().push(Destination.Intro("raffi", rematch = true)).replaceTop(Destination.Training("raffi"))
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
    }
}

class TutorBoardsBackTest {
    @Test
    fun systemBackFromTutorBoardsReturnsToTheCollectiblesGrid() {
        val stack = BackStack().selectTab(Destination.Collectibles).push(Destination.TutorBoards)
        assertEquals(Destination.TutorBoards, stack.current)
        assertEquals(true, stack.canGoBack)
        val back = FirstRun.back(stack, app.chesstier.journey.BoardPreference(app.chesstier.data.InMemoryKeyValueStore()))
        assertEquals(Destination.Collectibles, back.current)
        assertEquals(emptyList(), back.screens)
    }

    @Test
    fun tutorBoardsKeySurvivesSavedState() {
        val stack = BackStack().selectTab(Destination.Collectibles).push(Destination.TutorBoards)
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
    }
}

class TutorVideosBackTest {
    // AC-TAB-07: "Voltar do sistema volta para Colecionáveis".
    @Test
    fun `AC-TAB-07 system back from Videos returns to Colecionaveis`() {
        val stack = BackStack().selectTab(Destination.Collectibles).push(Destination.TutorVideos)
        assertEquals(Destination.TutorVideos, stack.current)
        val back = FirstRun.back(stack, app.chesstier.journey.BoardPreference(app.chesstier.data.InMemoryKeyValueStore()))
        assertEquals(Destination.Collectibles, back.current)
        assertEquals(emptyList(), back.screens)
    }

    @Test
    fun tutorVideosKeySurvivesSavedState() {
        val stack = BackStack().selectTab(Destination.Collectibles).push(Destination.TutorVideos)
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
    }
}

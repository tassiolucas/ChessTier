package app.chesstier.gate

import app.chesstier.intro.IntroTimeline
import app.chesstier.journey.Roster
import app.chesstier.badge.collectibles
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.game.PlayerColor
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.navigation.LaunchTarget
import app.chesstier.ui.badge.BadgeEarnedScreen
import app.chesstier.ui.badge.CollectibleDetail
import app.chesstier.ui.intro.InteractionScreen
import androidx.compose.ui.Modifier
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-AUL-53: prints das telas que mostram o Raffi com a arte oficial, em celular pequeno (320x568) e normal (360x800), retrato e paisagem, dia e noite.
 * Saem em `build/reports/raffi-oficial` (a pasta `docs/screenshots/raffi-oficial` recebe a cópia aprovada). Não compara golden.
 */
internal class RaffiOficialScreenshotTest {
    private val raffi = checkNotNull(Roster.byId("raffi"))
    private val out = File(System.getProperty("raffi.prints", "build/reports/raffi-oficial")).apply { mkdirs() }

    private val phones = listOf("pequeno" to (320 to 568), "normal" to (360 to 800))

    private fun link(t: String) = checkNotNull(LaunchTarget.resolve(t))

    /** Floor 2 open (Sarah beaten, Raffi's challenge not yet won). */
    private val raffiBadge = checkNotNull(
        app.chesstier.badge.resolveChallenge(
            JourneyProgress(listOf(FloorProgress.Won, FloorProgress.ChallengeOpen(4)) + List(Roster.FLOORS - 2) { FloorProgress.Locked }), 2, 1.0, 612,
        )?.badge,
    )

    private val screens: List<GateScreen> = listOf(
        GateScreen("inicio", "raffi", link("home"), lessonsDone = 3, journey = PROGRESS_JOURNEY),
        GateScreen("mapa", "raffi", link("lessons"), lessonsDone = 3, journey = PROGRESS_JOURNEY),
        GateScreen("trilha-prova", "raffi", link("lessons/trail/raffi"), lessonsDone = 15, journey = PROGRESS_JOURNEY),
        GateScreen("apresentacao-corpo-inteiro", "raffi", direct = { InteractionScreen(raffi, IntroTimeline().stateAt(4000), false, {}, modifier = Modifier, portrait = null) }),
        GateScreen("interacao-dia-da-prova", "raffi", direct = { InteractionScreen(raffi, IntroTimeline().stateAt(IntroTimeline().durationMs), false, {}, modifier = Modifier) }),
        GateScreen("licao", "raffi", full(Destination.PlayLesson(1, "raffi")), board = true, journey = PROGRESS_JOURNEY) { f -> check(f.startTrailPuzzle(TutorLessons.RAFFI.lessons[0], TutorLessons.RAFFI)) },
        GateScreen("partida", "raffi", full(Destination.Match()), board = true, journey = PROGRESS_JOURNEY, lessonsDone = 15) { it.startGame(PlayerColor.WHITE) },
        GateScreen("insignia", "raffi", direct = { BadgeEarnedScreen(raffiBadge, onContinue = {}) }),
        GateScreen("insignia-detalhe", "raffi", direct = { CollectibleDetail(collectibles(PROGRESS_JOURNEY).first { it.opponentId == "raffi" }, 12, onBack = {}, modifier = Modifier) }),
        GateScreen("jogo-livre-elenco", "raffi", link("free-play/setup"), taps = listOf("Começar a partida"), modal = true) { it.markIntroVideoSeen("sarah"); it.markIntroVideoSeen("raffi") },
    )

    private val scrolling = mapOf("inicio" to "home-portrait", "insignia" to "tutor-portrait-raffi", "insignia-detalhe" to "tutor-portrait-raffi", "jogo-livre-elenco" to "@end")

    private fun full(d: Destination.FullScreen) = BackStack(screens = listOf(d))

    @Test fun printsOfEveryScreenWithRaffi() {
        val only = System.getenv("RAFFI_ONLY")?.split(',')
        var n = 0
        for (s in screens) {
            if (only != null && s.id !in only) continue
            for ((phone, size) in phones) for (night in listOf(false, true)) for (landscape in listOf(false, true)) {
                val (w, h) = if (landscape) size.second to size.first else size
                val name = "${s.id}-$phone-${if (landscape) "paisagem" else "retrato"}-${if (night) "noite" else "dia"}.png"
                File(out, name).writeBytes(PrintGate.capture(s, w, h, night)); n++
                // Long screens: the Raffi's card/portrait may sit below the fold, so the print scrolled to the portrait is the proof.
                scrolling[s.id]?.let { tag -> File(out, name.replace(".png", "-rolado.png")).writeBytes(PrintGate.capture(s, w, h, night, scrollToTag = tag)); n++ }
            }
        }
        assertTrue(n > 0)
    }
}

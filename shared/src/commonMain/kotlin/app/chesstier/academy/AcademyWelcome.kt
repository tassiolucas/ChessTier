package app.chesstier.academy

import app.chesstier.data.KeyValueStore

/** What the welcome sheet shows right now; the Composable only renders it. */
data class AcademyWelcomeUi(val visible: Boolean = false, val dontShowAgain: Boolean = false)

/**
 * Display rule of the Academia welcome sheet (#481).
 * Opens on entering the Academia until the person ticks "Não exibir mais" (persisted), and only once per app run,
 * so coming back from an area does not reopen it. The "?" button always reopens it.
 */
class AcademyWelcome(private val store: KeyValueStore) {
    private var shownThisRun = false

    /** True once the person confirmed with "Não exibir mais" checked; survives restarts. */
    var suppressed: Boolean
        get() = store.getString(KEY) == "1"
        private set(value) = store.putString(KEY, if (value) "1" else "0")

    /** The state to start with when the Academia opens. */
    fun onEntry(): AcademyWelcomeUi {
        if (suppressed || shownThisRun) return AcademyWelcomeUi()
        shownThisRun = true
        return AcademyWelcomeUi(visible = true)
    }

    /** The "?" button: opens regardless of the rule, with the checkbox reflecting what is saved. */
    fun onHelp(): AcademyWelcomeUi {
        shownThisRun = true
        return AcademyWelcomeUi(visible = true, dontShowAgain = suppressed)
    }

    fun onToggle(ui: AcademyWelcomeUi) = ui.copy(dontShowAgain = !ui.dontShowAgain)

    /** "Entendi" (or closing): saves the checkbox, so unticking it from the "?" re-enables the automatic opening. */
    fun onConfirm(ui: AcademyWelcomeUi): AcademyWelcomeUi {
        suppressed = ui.dontShowAgain
        return ui.copy(visible = false)
    }

    private companion object {
        const val KEY = "academy_welcome_suppressed"
    }
}

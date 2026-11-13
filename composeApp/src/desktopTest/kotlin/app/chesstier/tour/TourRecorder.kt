package app.chesstier.tour

import java.io.File

enum class StepStatus { OK, FAILED, KNOWN_DEFECT }

/** One numbered step of the tour. [detail] is the exception text for failed steps, the defect reference otherwise. */
data class TourStep(val number: Int, val slug: String, val title: String, val status: StepStatus, val detail: String) {
    val fileName: String get() = "%02d-%s.png".format(number, slug)
}

/** Raised to stop the current leg after a failed step: the app state after a crash cannot be trusted. */
class LegAborted(val step: TourStep) : RuntimeException("Step ${step.number} (${step.slug}) failed: ${step.detail}")

/**
 * Records the steps of one tour (day or night): runs each action, captures a screenshot named
 * `NN-slug.png` even when the action throws, and keeps the result.
 *
 * A step marked with a `knownDefect` reference that fails is reported as [StepStatus.KNOWN_DEFECT] and does not
 * fail the tour, unless [strict] is on. When the defect gets fixed the step simply turns [StepStatus.OK]:
 * no follow-up commit is needed to keep CI green.
 */
class TourRecorder(
    val dir: File,
    private val strict: Boolean,
    private val capture: (File) -> Unit,
) {
    private val recorded = mutableListOf<TourStep>()
    val steps: List<TourStep> get() = recorded

    /** Runs [action]; on failure records it and throws [LegAborted] so the caller leaves the leg. */
    fun step(slug: String, title: String, knownDefect: String? = null, action: () -> Unit) {
        dir.mkdirs()
        val failure = runCatching(action).exceptionOrNull()
        val status = when {
            failure == null -> StepStatus.OK
            knownDefect != null && !strict -> StepStatus.KNOWN_DEFECT
            else -> StepStatus.FAILED
        }
        val detail = when {
            failure == null -> ""
            status == StepStatus.KNOWN_DEFECT -> "$knownDefect: ${failure.summary()}"
            else -> failure.summary()
        }
        val step = TourStep(recorded.size + 1, slug, title, status, detail)
        recorded += step
        println("TOUR step ${step.number} ${step.slug} ${step.status} ${step.detail}")
        runCatching { capture(File(dir, step.fileName)) }
        if (failure != null) throw LegAborted(step)
    }

    fun failures(): List<TourStep> = recorded.filter { it.status == StepStatus.FAILED }

    /** Persists the steps so the gallery can be built from both runs. */
    fun save() {
        dir.mkdirs()
        File(dir, "steps.tsv").writeText(
            recorded.joinToString("\n") { listOf(it.number, it.slug, it.title, it.status, it.detail).joinToString("\t") },
        )
    }

    /** Fails with the name of every failed step. */
    fun assertNoFailures() {
        val failed = failures()
        if (failed.isNotEmpty()) {
            error("Tour failed at: " + failed.joinToString("; ") { "step ${it.number} '${it.slug}' (${it.detail})" })
        }
    }

    private fun Throwable.summary(): String =
        "${this::class.simpleName}: ${message.orEmpty()}".replace(Regex("\\s+"), " ").take(300)
}

package app.chesstier.engagement

import app.chesstier.data.KeyValueStore
import app.chesstier.platform.SystemTimeSource
import app.chesstier.platform.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

/**
 * Treino de hoje, meta do dia e ofensiva (AC-TRE-19..22), guardados no mesmo armazenamento local do progresso.
 * Relógio e fuso entram pelo construtor. O treino de um dia que já passou é descartado; um passo feito depois da virada do
 * dia não fecha o treino do dia anterior. Fechar todos os passos cumpre a meta do dia e soma à ofensiva uma vez só.
 */
class EngagementTracker(
    private val store: KeyValueStore,
    private val time: TimeSource = SystemTimeSource,
    private val offset: UtcOffset = DeviceUtcOffset,
    /** Chamado uma vez por dia, ao cumprir a meta, com a ofensiva já somada (o XP da conclusão entra por aqui, AC-TRE-24). */
    private val onGoalMet: (Streak) -> Unit = {},
) {
    private val _streak = MutableStateFlow(loadStreak())
    private val _workout = MutableStateFlow(loadWorkout())
    val streak: StateFlow<Streak> = _streak
    val workout: StateFlow<TodayWorkout?> = _workout

    init { refresh() }

    /** Hoje no fuso do aparelho. */
    fun today(): Long = LocalDay.of(time.nowMs(), offset)

    /** Chamar quando o app volta ao primeiro plano ou a Início aparece: vira o dia, fecha as contas da ofensiva. */
    fun refresh() {
        val today = today()
        val synced = _streak.value.sync(today)
        if (synced != _streak.value) saveStreak(synced)
        _workout.value?.takeIf { it.day != today }?.let { saveWorkout(null) }
    }

    /** O treino de hoje: o que já existe hoje, ou um novo montado de [plan]. */
    fun startWorkout(plan: WorkoutPlan): TodayWorkout {
        refresh()
        _workout.value?.let { return it }
        return TodayWorkout.of(today(), plan).also { saveWorkout(it) }
    }

    /** A pessoa fez o passo [kind]. Ao fechar o último passo a meta do dia é cumprida. */
    fun stepDone(kind: StepKind) {
        refresh()
        val current = _workout.value ?: return
        val next = current.done(kind)
        if (next == current) return
        saveWorkout(next)
        if (next.completed) {
            val before = _streak.value
            saveStreak(before.recordGoalMet(next.day))
            if (_streak.value != before) onGoalMet(_streak.value)
        }
    }

    private fun saveStreak(s: Streak) {
        _streak.value = s
        runCatching { store.putString(STREAK_KEY, json.encodeToString(Streak.serializer(), s)) }
    }

    private fun saveWorkout(w: TodayWorkout?) {
        _workout.value = w
        runCatching { store.putString(WORKOUT_KEY, w?.let { json.encodeToString(TodayWorkout.serializer(), it) } ?: "") }
    }

    private fun loadStreak(): Streak =
        store.getString(STREAK_KEY)?.let { runCatching { json.decodeFromString(Streak.serializer(), it).sanitized() }.getOrNull() } ?: Streak()

    private fun loadWorkout(): TodayWorkout? =
        store.getString(WORKOUT_KEY)?.takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString(TodayWorkout.serializer(), it) }.getOrNull() }
            ?.takeIf { it.steps.isNotEmpty() && it.steps.size <= 3 }

    private companion object {
        const val STREAK_KEY = "engagement_streak"
        const val WORKOUT_KEY = "engagement_workout"
        val json = Json { ignoreUnknownKeys = true }
    }
}

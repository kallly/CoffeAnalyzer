package io.github.kallly.coffeeanalyzer.data

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Fondé sur l'heure de départ : continue même si l'appli est fermée. */
data class TimerState(val startedAt: Long? = null, val accumulated: Long = 0, val laps: List<Long> = emptyList()) {
    val running get() = startedAt != null
    fun elapsed(now: Long): Long = accumulated + (startedAt?.let { (now - it).coerceAtLeast(0) } ?: 0)
    val isEmpty get() = !running && accumulated == 0L
}

class TimerStore(private val prefs: SharedPreferences, private val now: () -> Long = System::currentTimeMillis) {
    private val mutable = MutableStateFlow(
        TimerState(
            prefs.getLong("start", 0).takeIf { it > 0 },
            prefs.getLong("acc", 0),
            prefs.getString("laps", "").orEmpty().split(',').mapNotNull(String::toLongOrNull),
        ),
    )
    val state: StateFlow<TimerState> = mutable

    fun toggle() = set(
        mutable.value.let {
            if (it.running) it.copy(startedAt = null, accumulated = it.elapsed(now())) else it.copy(startedAt = now())
        },
    )

    fun lap() = set(mutable.value.let { it.copy(laps = it.laps + it.elapsed(now())) })
    fun reset() = set(TimerState())

    private fun set(s: TimerState) {
        mutable.value = s
        prefs.edit {
            putLong("start", s.startedAt ?: 0)
            putLong("acc", s.accumulated)
            putString("laps", s.laps.joinToString(","))
        }
    }
}

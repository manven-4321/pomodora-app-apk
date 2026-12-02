package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.pomodoroDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pomodoro_preferences"
)

enum class TimerMode {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class PomodoroSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val cyclesBeforeLongBreak: Int = 4,
    val continuousFlow: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val keepScreenOn: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
) {
    fun durationMillisFor(mode: TimerMode): Long {
        val minutes = when (mode) {
            TimerMode.FOCUS -> focusMinutes
            TimerMode.SHORT_BREAK -> shortBreakMinutes
            TimerMode.LONG_BREAK -> longBreakMinutes
        }
        return minutes * 60_000L
    }
}

data class DailyStats(
    val completedSessions: Int = 0,
    val focusedMinutes: Int = 0,
)

data class StoredPomodoroData(
    val settings: PomodoroSettings = PomodoroSettings(),
    val todayStats: DailyStats = DailyStats(),
)

class PomodoroPreferencesRepository(
    private val context: Context,
) {
    private object Keys {
        val FOCUS_MINUTES = intPreferencesKey("focus_minutes")
        val SHORT_BREAK_MINUTES = intPreferencesKey("short_break_minutes")
        val LONG_BREAK_MINUTES = intPreferencesKey("long_break_minutes")
        val CYCLES_BEFORE_LONG = intPreferencesKey("cycles_before_long")
        val CONTINUOUS_FLOW = booleanPreferencesKey("continuous_flow")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val STATS_DAY_KEY = longPreferencesKey("stats_day_key")
        val TODAY_SESSIONS = intPreferencesKey("today_sessions")
        val TODAY_MINUTES = intPreferencesKey("today_minutes")
    }

    val dataFlow: Flow<StoredPomodoroData> = context.pomodoroDataStore.data.map { prefs ->
        val settings = PomodoroSettings(
            focusMinutes = (prefs[Keys.FOCUS_MINUTES] ?: 25).coerceIn(5, 60),
            shortBreakMinutes = (prefs[Keys.SHORT_BREAK_MINUTES] ?: 5).coerceIn(1, 15),
            longBreakMinutes = (prefs[Keys.LONG_BREAK_MINUTES] ?: 15).coerceIn(5, 30),
            cyclesBeforeLongBreak = (prefs[Keys.CYCLES_BEFORE_LONG] ?: 4).coerceIn(2, 6),
            continuousFlow = prefs[Keys.CONTINUOUS_FLOW] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                runCatching { ThemeMode.valueOf(raw) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
        )

        val currentDay = currentDayStamp()
        val storedDay = prefs[Keys.STATS_DAY_KEY] ?: currentDay
        val stats = if (storedDay == currentDay) {
            DailyStats(
                completedSessions = (prefs[Keys.TODAY_SESSIONS] ?: 0).coerceAtLeast(0),
                focusedMinutes = (prefs[Keys.TODAY_MINUTES] ?: 0).coerceAtLeast(0),
            )
        } else {
            DailyStats()
        }

        StoredPomodoroData(settings = settings, todayStats = stats)
    }

    suspend fun updateSettings(settings: PomodoroSettings) {
        context.pomodoroDataStore.edit { prefs ->
            prefs[Keys.FOCUS_MINUTES] = settings.focusMinutes.coerceIn(5, 60)
            prefs[Keys.SHORT_BREAK_MINUTES] = settings.shortBreakMinutes.coerceIn(1, 15)
            prefs[Keys.LONG_BREAK_MINUTES] = settings.longBreakMinutes.coerceIn(5, 30)
            prefs[Keys.CYCLES_BEFORE_LONG] = settings.cyclesBeforeLongBreak.coerceIn(2, 6)
            prefs[Keys.CONTINUOUS_FLOW] = settings.continuousFlow
            prefs[Keys.SOUND_ENABLED] = settings.soundEnabled
            prefs[Keys.HAPTICS_ENABLED] = settings.hapticsEnabled
            prefs[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = settings.dynamicColor
        }
    }

    suspend fun recordCompletedFocus(minutesFocused: Int) {
        val currentDay = currentDayStamp()
        context.pomodoroDataStore.edit { prefs ->
            val storedDay = prefs[Keys.STATS_DAY_KEY] ?: currentDay
            val previousSessions = if (storedDay == currentDay) (prefs[Keys.TODAY_SESSIONS] ?: 0) else 0
            val previousMinutes = if (storedDay == currentDay) (prefs[Keys.TODAY_MINUTES] ?: 0) else 0
            prefs[Keys.STATS_DAY_KEY] = currentDay
            prefs[Keys.TODAY_SESSIONS] = previousSessions + 1
            prefs[Keys.TODAY_MINUTES] = previousMinutes + minutesFocused.coerceAtLeast(1)
        }
    }

    suspend fun resetTodayStats() {
        val currentDay = currentDayStamp()
        context.pomodoroDataStore.edit { prefs ->
            prefs[Keys.STATS_DAY_KEY] = currentDay
            prefs[Keys.TODAY_SESSIONS] = 0
            prefs[Keys.TODAY_MINUTES] = 0
        }
    }

    private fun currentDayStamp(): Long {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR).toLong()
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR).toLong()
        return year * 1000L + dayOfYear
    }
}

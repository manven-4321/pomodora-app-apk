package com.example.ui

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DailyProgress
import com.example.data.DailyProgressRepository
import com.example.data.DailyStats
import com.example.data.DateKeyUtils
import com.example.data.PomodoroPreferencesRepository
import com.example.data.PomodoroSettings
import com.example.data.ThemeMode
import com.example.data.TimerMode
import com.example.util.FeedbackController
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface ProgressSyncState {
    data object Loading : ProgressSyncState
    data class Success(val items: List<DailyProgress>) : ProgressSyncState
    data class Error(val message: String) : ProgressSyncState
}

data class PomodoroUiState(
    val mode: TimerMode = TimerMode.FOCUS,
    val remainingMillis: Long = 25 * 60_000L,
    val totalMillis: Long = 25 * 60_000L,
    val isRunning: Boolean = false,
    val hasStarted: Boolean = false,
    val completedFocusInCycle: Int = 0,
    val settings: PomodoroSettings = PomodoroSettings(),
    val todayStats: DailyStats = DailyStats(),
    val isSettingsOpen: Boolean = false,
) {
    val progress: Float
        get() = if (totalMillis <= 0L) 0f else (remainingMillis.toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)

    val formattedTime: String
        get() {
            val totalSeconds = ((remainingMillis + 999L) / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return "%02d:%02d".format(minutes, seconds)
        }

    val currentCycleNumber: Int
        get() {
            val cycles = settings.cyclesBeforeLongBreak.coerceAtLeast(1)
            return when (mode) {
                TimerMode.FOCUS -> (completedFocusInCycle % cycles) + 1
                TimerMode.SHORT_BREAK -> completedFocusInCycle.coerceIn(1, cycles)
                TimerMode.LONG_BREAK -> cycles
            }
        }

    val canReset: Boolean
        get() = isRunning || hasStarted || remainingMillis != totalMillis
}

class PomodoroViewModel(
    private val currentUserId: String,
    private val preferencesRepository: PomodoroPreferencesRepository,
    private val progressRepository: DailyProgressRepository,
    private val feedbackController: FeedbackController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    val progressState: StateFlow<ProgressSyncState> = progressRepository
        .observeAllProgress(currentUserId)
        .map<List<DailyProgress>, ProgressSyncState> { items -> ProgressSyncState.Success(items) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing daily progress", rootError)
            emit(ProgressSyncState.Error(rootError.localizedMessage ?: "Unable to sync progress"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ProgressSyncState.Loading,
        )

    private var timerJob: Job? = null
    private var targetEndElapsedMs: Long = 0L
    private var initialLoaded = false

    init {
        viewModelScope.launch {
            preferencesRepository.dataFlow.collect { stored ->
                _uiState.update { current ->
                    val shouldSyncDuration = !initialLoaded || (!current.isRunning && !current.hasStarted)
                    val updatedDuration = stored.settings.durationMillisFor(current.mode)
                    initialLoaded = true
                    current.copy(
                        settings = stored.settings,
                        remainingMillis = if (shouldSyncDuration) updatedDuration else current.remainingMillis,
                        totalMillis = if (shouldSyncDuration) updatedDuration else current.totalMillis,
                        completedFocusInCycle = current.completedFocusInCycle.coerceAtMost(
                            stored.settings.cyclesBeforeLongBreak
                        ),
                    )
                }
            }
        }

        // Keep today's counter synced with Firestore daily progress
        viewModelScope.launch {
            progressState.collect { syncState ->
                if (syncState is ProgressSyncState.Success) {
                    val todayKey = DateKeyUtils.today().dateKey
                    val todayEntry = syncState.items.firstOrNull {
                        it.dateKey == todayKey || it.id == todayKey
                    }
                    _uiState.update { current ->
                        current.copy(
                            todayStats = DailyStats(
                                completedSessions = todayEntry?.focusSessions ?: 0,
                                focusedMinutes = todayEntry?.focusMinutes ?: 0,
                            )
                        )
                    }
                }
            }
        }
    }

    fun toggleStartPause() {
        val state = _uiState.value
        feedbackController.playLightTap(state.settings.hapticsEnabled)
        if (state.isRunning) {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    fun resetTimer() {
        val state = _uiState.value
        feedbackController.playLightTap(state.settings.hapticsEnabled)
        stopTicker()
        val duration = state.settings.durationMillisFor(state.mode)
        _uiState.update {
            it.copy(
                remainingMillis = duration,
                totalMillis = duration,
                isRunning = false,
                hasStarted = false,
            )
        }
    }

    fun selectMode(mode: TimerMode) {
        val state = _uiState.value
        if (state.mode == mode) return
        feedbackController.playLightTap(state.settings.hapticsEnabled)
        stopTicker()
        val duration = state.settings.durationMillisFor(mode)
        val cycles = state.settings.cyclesBeforeLongBreak.coerceAtLeast(1)
        val adjustedCompleted = when (mode) {
            TimerMode.FOCUS -> if (state.completedFocusInCycle >= cycles) 0 else state.completedFocusInCycle
            TimerMode.SHORT_BREAK -> state.completedFocusInCycle.coerceIn(1, cycles)
            TimerMode.LONG_BREAK -> cycles
        }
        _uiState.update {
            it.copy(
                mode = mode,
                remainingMillis = duration,
                totalMillis = duration,
                isRunning = false,
                hasStarted = false,
                completedFocusInCycle = adjustedCompleted,
            )
        }
    }

    fun skipSession() {
        val state = _uiState.value
        val wasRunning = state.isRunning
        feedbackController.playLightTap(state.settings.hapticsEnabled)
        stopTicker()
        advanceToNextSession(shouldContinueRunning = wasRunning && state.settings.continuousFlow)
    }

    fun addOneMinute() {
        val state = _uiState.value
        feedbackController.playLightTap(state.settings.hapticsEnabled)
        val extraMillis = 60_000L
        if (state.isRunning) {
            targetEndElapsedMs += extraMillis
        }
        _uiState.update { current ->
            val newRemaining = current.remainingMillis + extraMillis
            val newTotal = maxOf(current.totalMillis + extraMillis, newRemaining)
            current.copy(
                remainingMillis = newRemaining,
                totalMillis = newTotal,
            )
        }
    }

    fun setSettingsOpen(open: Boolean) {
        _uiState.update { it.copy(isSettingsOpen = open) }
    }

    fun updateSettings(transform: (PomodoroSettings) -> PomodoroSettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update { current ->
            val shouldSyncDuration = !current.isRunning && !current.hasStarted
            val newDuration = updated.durationMillisFor(current.mode)
            current.copy(
                settings = updated,
                remainingMillis = if (shouldSyncDuration) newDuration else current.remainingMillis,
                totalMillis = if (shouldSyncDuration) newDuration else current.totalMillis,
            )
        }
        viewModelScope.launch {
            preferencesRepository.updateSettings(updated)
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        updateSettings { it.copy(themeMode = themeMode) }
    }

    fun restoreDefaultSettings() {
        val currentTheme = _uiState.value.settings.themeMode
        val currentDynamic = _uiState.value.settings.dynamicColor
        updateSettings {
            PomodoroSettings(
                themeMode = currentTheme,
                dynamicColor = currentDynamic,
            )
        }
    }

    fun resetTodayStats() {
        viewModelScope.launch {
            preferencesRepository.resetTodayStats()
            progressRepository.deleteDayProgress(DateKeyUtils.today().dateKey)
        }
    }

    private fun startTimer() {
        val state = _uiState.value
        val startMillis = if (state.remainingMillis <= 0L) {
            state.settings.durationMillisFor(state.mode)
        } else {
            state.remainingMillis
        }

        targetEndElapsedMs = SystemClock.elapsedRealtime() + startMillis
        _uiState.update {
            it.copy(
                remainingMillis = startMillis,
                totalMillis = if (it.totalMillis < startMillis) startMillis else it.totalMillis,
                isRunning = true,
                hasStarted = true,
            )
        }

        stopTicker()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val remaining = (targetEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _uiState.update { it.copy(remainingMillis = remaining) }
                if (remaining <= 0L) {
                    onTimerCompleted()
                    break
                }
                delay(50L)
            }
        }
    }

    private fun pauseTimer() {
        stopTicker()
        val remaining = (targetEndElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                remainingMillis = remaining,
                isRunning = false,
            )
        }
    }

    private fun onTimerCompleted() {
        stopTicker()
        val state = _uiState.value
        feedbackController.playSessionComplete(
            soundEnabled = state.settings.soundEnabled,
            hapticsEnabled = state.settings.hapticsEnabled,
        )
        if (state.mode == TimerMode.FOCUS) {
            val focusedMinutes = ((state.totalMillis + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
            val cycles = state.settings.cyclesBeforeLongBreak.coerceAtLeast(1)
            val completesFullCycle = (state.completedFocusInCycle + 1) >= cycles
            viewModelScope.launch {
                preferencesRepository.recordCompletedFocus(focusedMinutes)
                progressRepository.recordFocusSession(
                    minutesFocused = focusedMinutes,
                    completedCycle = completesFullCycle,
                )
            }
        }
        advanceToNextSession(shouldContinueRunning = state.settings.continuousFlow)
    }

    /**
     * Sequence: (Focus -> Short Break) x N -> Long Break -> Repeat continuously.
     * Example for N = 4:
     *   Focus 1 -> Short 1 -> Focus 2 -> Short 2 -> Focus 3 -> Short 3 -> Focus 4 -> Short 4 -> Long -> Focus 1 ...
     */
    private fun advanceToNextSession(shouldContinueRunning: Boolean) {
        val state = _uiState.value
        val cycles = state.settings.cyclesBeforeLongBreak.coerceAtLeast(1)

        val (nextMode, nextCompletedInCycle) = when (state.mode) {
            TimerMode.FOCUS -> {
                val updatedCount = (state.completedFocusInCycle + 1).coerceAtMost(cycles)
                TimerMode.SHORT_BREAK to updatedCount
            }
            TimerMode.SHORT_BREAK -> {
                if (state.completedFocusInCycle >= cycles) {
                    TimerMode.LONG_BREAK to cycles
                } else {
                    TimerMode.FOCUS to state.completedFocusInCycle
                }
            }
            TimerMode.LONG_BREAK -> TimerMode.FOCUS to 0
        }

        val nextDuration = state.settings.durationMillisFor(nextMode)
        _uiState.update {
            it.copy(
                mode = nextMode,
                remainingMillis = nextDuration,
                totalMillis = nextDuration,
                isRunning = false,
                hasStarted = false,
                completedFocusInCycle = nextCompletedInCycle,
            )
        }

        if (shouldContinueRunning) {
            startTimer()
        }
    }

    private fun stopTicker() {
        timerJob?.cancel()
        timerJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopTicker()
    }

    private companion object {
        const val TAG = "PomodoroVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

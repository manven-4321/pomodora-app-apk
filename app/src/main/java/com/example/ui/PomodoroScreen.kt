package com.example.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.TimerMode
import com.example.ui.components.ExpressiveTimerDial
import com.example.ui.components.SettingsSheet
import com.example.ui.stats.StatsScreen

enum class PomodoroTab {
    TIMER,
    STATS,
}

@Composable
fun PomodoroScreen(
    viewModel: PomodoroViewModel,
    userEmail: String?,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val progressSyncState by viewModel.progressState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(PomodoroTab.TIMER) }

    BackHandler(enabled = activeTab == PomodoroTab.STATS) {
        activeTab = PomodoroTab.TIMER
    }

    // Keep screen awake while actively running a timer session if enabled in settings
    val view = LocalView.current
    val keepAwake = uiState.isRunning && uiState.settings.keepScreenOn
    DisposableEffect(view, keepAwake) {
        val window = (view.context as? Activity)?.window
        if (keepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val targetAccent = when (uiState.mode) {
        TimerMode.FOCUS -> colorScheme.primary
        TimerMode.SHORT_BREAK -> colorScheme.tertiary
        TimerMode.LONG_BREAK -> colorScheme.secondary
    }
    val targetOnAccent = when (uiState.mode) {
        TimerMode.FOCUS -> colorScheme.onPrimary
        TimerMode.SHORT_BREAK -> colorScheme.onTertiary
        TimerMode.LONG_BREAK -> colorScheme.onSecondary
    }
    val targetAccentContainer = when (uiState.mode) {
        TimerMode.FOCUS -> colorScheme.primaryContainer
        TimerMode.SHORT_BREAK -> colorScheme.tertiaryContainer
        TimerMode.LONG_BREAK -> colorScheme.secondaryContainer
    }
    val targetOnAccentContainer = when (uiState.mode) {
        TimerMode.FOCUS -> colorScheme.onPrimaryContainer
        TimerMode.SHORT_BREAK -> colorScheme.onTertiaryContainer
        TimerMode.LONG_BREAK -> colorScheme.onSecondaryContainer
    }

    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(320),
        label = "accent_color",
    )
    val onAccentColor by animateColorAsState(
        targetValue = targetOnAccent,
        animationSpec = tween(320),
        label = "on_accent_color",
    )
    val accentContainerColor by animateColorAsState(
        targetValue = targetAccentContainer,
        animationSpec = tween(320),
        label = "accent_container_color",
    )
    val onAccentContainerColor by animateColorAsState(
        targetValue = targetOnAccentContainer,
        animationSpec = tween(320),
        label = "on_accent_container_color",
    )

    val statusLabel = when {
        uiState.isRunning -> when (uiState.mode) {
            TimerMode.FOCUS -> stringResource(
                R.string.focus_cycle_progress,
                uiState.currentCycleNumber,
                uiState.settings.cyclesBeforeLongBreak,
            )
            TimerMode.SHORT_BREAK -> stringResource(
                R.string.short_break_cycle_progress,
                uiState.currentCycleNumber,
                uiState.settings.cyclesBeforeLongBreak,
            )
            TimerMode.LONG_BREAK -> stringResource(R.string.mode_long_break_full)
        }
        uiState.hasStarted -> stringResource(R.string.status_paused)
        else -> when (uiState.mode) {
            TimerMode.FOCUS -> stringResource(
                R.string.focus_cycle_progress,
                uiState.currentCycleNumber,
                uiState.settings.cyclesBeforeLongBreak,
            )
            TimerMode.SHORT_BREAK -> stringResource(
                R.string.short_break_cycle_progress,
                uiState.currentCycleNumber,
                uiState.settings.cyclesBeforeLongBreak,
            )
            TimerMode.LONG_BREAK -> stringResource(R.string.mode_long_break_full)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp && maxWidth > maxHeight

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colorScheme.surface,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = colorScheme.surfaceContainerLow,
                        tonalElevation = 0.dp,
                    ) {
                        NavigationBarItem(
                            selected = activeTab == PomodoroTab.TIMER,
                            onClick = { activeTab = PomodoroTab.TIMER },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == PomodoroTab.TIMER) {
                                        Icons.Rounded.Timer
                                    } else {
                                        Icons.Outlined.Timer
                                    },
                                    contentDescription = stringResource(R.string.nav_timer),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_timer)) },
                            modifier = Modifier.testTag("nav_timer_tab"),
                        )
                        NavigationBarItem(
                            selected = activeTab == PomodoroTab.STATS,
                            onClick = { activeTab = PomodoroTab.STATS },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == PomodoroTab.STATS) {
                                        Icons.Rounded.CalendarMonth
                                    } else {
                                        Icons.Outlined.CalendarMonth
                                    },
                                    contentDescription = stringResource(R.string.nav_stats),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_stats)) },
                            modifier = Modifier.testTag("nav_stats_tab"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = colorScheme.surfaceContainerLow,
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        NavigationRailItem(
                            selected = activeTab == PomodoroTab.TIMER,
                            onClick = { activeTab = PomodoroTab.TIMER },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == PomodoroTab.TIMER) {
                                        Icons.Rounded.Timer
                                    } else {
                                        Icons.Outlined.Timer
                                    },
                                    contentDescription = stringResource(R.string.nav_timer),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_timer)) },
                            modifier = Modifier.testTag("nav_timer_tab"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        NavigationRailItem(
                            selected = activeTab == PomodoroTab.STATS,
                            onClick = { activeTab = PomodoroTab.STATS },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == PomodoroTab.STATS) {
                                        Icons.Rounded.CalendarMonth
                                    } else {
                                        Icons.Outlined.CalendarMonth
                                    },
                                    contentDescription = stringResource(R.string.nav_stats),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_stats)) },
                            modifier = Modifier.testTag("nav_stats_tab"),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (activeTab) {
                        PomodoroTab.TIMER -> TimerTabContent(
                            uiState = uiState,
                            statusLabel = statusLabel,
                            accentColor = accentColor,
                            onAccentColor = onAccentColor,
                            accentContainerColor = accentContainerColor,
                            onAccentContainerColor = onAccentContainerColor,
                            onOpenStats = { activeTab = PomodoroTab.STATS },
                            onOpenSettings = { viewModel.setSettingsOpen(true) },
                            onSelectMode = viewModel::selectMode,
                            onAddMinute = viewModel::addOneMinute,
                            onTogglePlayPause = viewModel::toggleStartPause,
                            onReset = viewModel::resetTimer,
                            onSkip = viewModel::skipSession,
                        )
                        PomodoroTab.STATS -> StatsScreen(
                            syncState = progressSyncState,
                            onOpenSettings = { viewModel.setSettingsOpen(true) },
                        )
                    }
                }
            }
        }
    }

    if (uiState.isSettingsOpen) {
        SettingsSheet(
            settings = uiState.settings,
            todayStats = uiState.todayStats,
            userEmail = userEmail,
            onDismiss = { viewModel.setSettingsOpen(false) },
            onUpdateSettings = viewModel::updateSettings,
            onUpdateThemeMode = viewModel::updateThemeMode,
            onResetToday = viewModel::resetTodayStats,
            onRestoreDefaults = viewModel::restoreDefaultSettings,
            onSignOut = {
                viewModel.setSettingsOpen(false)
                onSignOut()
            },
        )
    }
}

@Composable
private fun TimerTabContent(
    uiState: PomodoroUiState,
    statusLabel: String,
    accentColor: Color,
    onAccentColor: Color,
    accentContainerColor: Color,
    onAccentContainerColor: Color,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectMode: (TimerMode) -> Unit,
    onAddMinute: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        val availableWidth = maxWidth
        val availableHeight = maxHeight
        val isWideLandscape = availableWidth >= 560.dp && availableWidth > availableHeight

        if (isWideLandscape) {
            Column(modifier = Modifier.fillMaxSize()) {
                MinimalTopBar(
                    todaySessions = uiState.todayStats.completedSessions,
                    accentColor = accentColor,
                    onClickToday = onOpenStats,
                    onOpenSettings = onOpenSettings,
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        ExpressiveTimerDial(
                            formattedTime = uiState.formattedTime,
                            progress = uiState.progress,
                            isRunning = uiState.isRunning,
                            hasStarted = uiState.hasStarted,
                            isFocusMode = uiState.mode == TimerMode.FOCUS,
                            statusLabel = statusLabel,
                            totalCycles = uiState.settings.cyclesBeforeLongBreak,
                            completedCycles = uiState.completedFocusInCycle,
                            accentColor = accentColor,
                            accentContainerColor = accentContainerColor,
                            onAccentContainerColor = onAccentContainerColor,
                            onAddMinute = onAddMinute,
                            modifier = Modifier.size(minOf(availableHeight - 80.dp, 310.dp)),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 380.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(28.dp),
                    ) {
                        ExpressiveModeSelector(
                            selectedMode = uiState.mode,
                            accentContainerColor = accentContainerColor,
                            onAccentContainerColor = onAccentContainerColor,
                            onSelectMode = onSelectMode,
                        )
                        ExpressiveControlsRow(
                            isRunning = uiState.isRunning,
                            canReset = uiState.canReset,
                            accentColor = accentColor,
                            onAccentColor = onAccentColor,
                            onTogglePlayPause = onTogglePlayPause,
                            onReset = onReset,
                            onSkip = onSkip,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MinimalTopBar(
                    todaySessions = uiState.todayStats.completedSessions,
                    accentColor = accentColor,
                    onClickToday = onOpenStats,
                    onOpenSettings = onOpenSettings,
                )

                Spacer(modifier = Modifier.height(14.dp))

                ExpressiveModeSelector(
                    selectedMode = uiState.mode,
                    accentContainerColor = accentContainerColor,
                    onAccentContainerColor = onAccentContainerColor,
                    onSelectMode = onSelectMode,
                )

                Spacer(modifier = Modifier.weight(1f))

                val dialSize = minOf(availableWidth - 16.dp, availableHeight * 0.50f, 340.dp)
                ExpressiveTimerDial(
                    formattedTime = uiState.formattedTime,
                    progress = uiState.progress,
                    isRunning = uiState.isRunning,
                    hasStarted = uiState.hasStarted,
                    isFocusMode = uiState.mode == TimerMode.FOCUS,
                    statusLabel = statusLabel,
                    totalCycles = uiState.settings.cyclesBeforeLongBreak,
                    completedCycles = uiState.completedFocusInCycle,
                    accentColor = accentColor,
                    accentContainerColor = accentContainerColor,
                    onAccentContainerColor = onAccentContainerColor,
                    onAddMinute = onAddMinute,
                    modifier = Modifier.size(dialSize),
                )

                Spacer(modifier = Modifier.weight(1f))

                ExpressiveControlsRow(
                    isRunning = uiState.isRunning,
                    canReset = uiState.canReset,
                    accentColor = accentColor,
                    onAccentColor = onAccentColor,
                    onTogglePlayPause = onTogglePlayPause,
                    onReset = onReset,
                    onSkip = onSkip,
                )

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun MinimalTopBar(
    todaySessions: Int,
    accentColor: Color,
    onClickToday: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onClickToday,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("today_counter_chip"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.today_sessions_count, todaySessions),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        FilledTonalIconButton(
            onClick = onOpenSettings,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = stringResource(R.string.action_settings),
            )
        }
    }
}

@Composable
private fun ExpressiveModeSelector(
    selectedMode: TimerMode,
    accentContainerColor: Color,
    onAccentContainerColor: Color,
    onSelectMode: (TimerMode) -> Unit,
) {
    val items = listOf(
        Triple(TimerMode.FOCUS, R.string.mode_focus, "mode_focus_tab"),
        Triple(TimerMode.SHORT_BREAK, R.string.mode_short_break, "mode_short_break_tab"),
        Triple(TimerMode.LONG_BREAK, R.string.mode_long_break, "mode_long_break_tab"),
    )

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 340.dp),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (mode, labelRes, tag) ->
                val isSelected = selectedMode == mode
                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) accentContainerColor else Color.Transparent,
                    animationSpec = tween(220),
                    label = "mode_pill_bg_${mode.name}",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        onAccentContainerColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(220),
                    label = "mode_pill_fg_${mode.name}",
                )

                Surface(
                    onClick = { onSelectMode(mode) },
                    shape = CircleShape,
                    color = pillColor,
                    contentColor = labelColor,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .testTag(tag),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveControlsRow(
    isRunning: Boolean,
    canReset: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onTogglePlayPause: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
) {
    val primaryCornerRadius by animateDpAsState(
        targetValue = if (isRunning) 24.dp else 40.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "play_pause_corner_radius",
    )

    val primaryWidth by animateDpAsState(
        targetValue = if (isRunning) 104.dp else 124.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "play_pause_width",
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            onClick = onReset,
            enabled = canReset,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
            ),
            modifier = Modifier
                .size(58.dp)
                .testTag("reset_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Replay,
                contentDescription = stringResource(R.string.action_reset),
                modifier = Modifier.size(24.dp),
            )
        }

        Surface(
            onClick = onTogglePlayPause,
            shape = RoundedCornerShape(primaryCornerRadius),
            color = accentColor,
            contentColor = onAccentColor,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .width(primaryWidth)
                .height(78.dp)
                .testTag("play_pause_button"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = isRunning,
                    transitionSpec = {
                        (fadeIn(tween(150)) + scaleIn(initialScale = 0.8f)) togetherWith
                            (fadeOut(tween(120)) + scaleOut(targetScale = 0.8f))
                    },
                    label = "play_pause_icon",
                ) { running ->
                    Icon(
                        imageVector = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (running) R.string.action_pause else R.string.action_start
                        ),
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }

        FilledTonalIconButton(
            onClick = onSkip,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier
                .size(58.dp)
                .testTag("skip_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.action_skip),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyStats
import com.example.data.PomodoroSettings
import com.example.data.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: PomodoroSettings,
    todayStats: DailyStats,
    userEmail: String?,
    onDismiss: () -> Unit,
    onUpdateSettings: ((PomodoroSettings) -> PomodoroSettings) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onResetToday: () -> Unit,
    onRestoreDefaults: () -> Unit,
    onSignOut: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FilledTonalIconButton(
                    onClick = onDismiss,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.testTag("settings_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Durations section
            SectionHeader(stringResource(R.string.settings_section_durations))
            SettingsGroupCard {
                DurationSliderRow(
                    label = stringResource(R.string.setting_focus_minutes),
                    valueText = stringResource(R.string.unit_min, settings.focusMinutes),
                    value = settings.focusMinutes.toFloat(),
                    valueRange = 5f..60f,
                    steps = 10,
                    testTag = "focus_duration_slider",
                    onValueChange = { minutes ->
                        val snapped = ((minutes / 5f).roundToInt() * 5).coerceIn(5, 60)
                        onUpdateSettings { it.copy(focusMinutes = snapped) }
                    },
                )
                GroupDivider()
                DurationSliderRow(
                    label = stringResource(R.string.setting_short_break_minutes),
                    valueText = stringResource(R.string.unit_min, settings.shortBreakMinutes),
                    value = settings.shortBreakMinutes.toFloat(),
                    valueRange = 1f..15f,
                    steps = 13,
                    testTag = "short_break_slider",
                    onValueChange = { minutes ->
                        onUpdateSettings { it.copy(shortBreakMinutes = minutes.roundToInt().coerceIn(1, 15)) }
                    },
                )
                GroupDivider()
                DurationSliderRow(
                    label = stringResource(R.string.setting_long_break_minutes),
                    valueText = stringResource(R.string.unit_min, settings.longBreakMinutes),
                    value = settings.longBreakMinutes.toFloat(),
                    valueRange = 5f..30f,
                    steps = 4,
                    testTag = "long_break_slider",
                    onValueChange = { minutes ->
                        val snapped = ((minutes / 5f).roundToInt() * 5).coerceIn(5, 30)
                        onUpdateSettings { it.copy(longBreakMinutes = snapped) }
                    },
                )
                GroupDivider()
                DurationSliderRow(
                    label = stringResource(R.string.setting_cycles_before_long),
                    valueText = stringResource(R.string.unit_cycles, settings.cyclesBeforeLongBreak),
                    value = settings.cyclesBeforeLongBreak.toFloat(),
                    valueRange = 2f..6f,
                    steps = 3,
                    testTag = "cycles_slider",
                    onValueChange = { count ->
                        onUpdateSettings { it.copy(cyclesBeforeLongBreak = count.roundToInt().coerceIn(2, 6)) }
                    },
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Flow & Feedback section
            SectionHeader(stringResource(R.string.settings_section_flow))
            SettingsGroupCard {
                ToggleRow(
                    title = stringResource(R.string.setting_continuous_flow),
                    subtitle = stringResource(
                        R.string.setting_continuous_flow_subtitle,
                        settings.cyclesBeforeLongBreak,
                    ),
                    checked = settings.continuousFlow,
                    testTag = "continuous_flow_switch",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(continuousFlow = enabled) }
                    },
                )
                GroupDivider()
                ToggleRow(
                    title = stringResource(R.string.setting_sound),
                    checked = settings.soundEnabled,
                    testTag = "sound_switch",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(soundEnabled = enabled) }
                    },
                )
                GroupDivider()
                ToggleRow(
                    title = stringResource(R.string.setting_haptics),
                    checked = settings.hapticsEnabled,
                    testTag = "haptics_switch",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(hapticsEnabled = enabled) }
                    },
                )
                GroupDivider()
                ToggleRow(
                    title = stringResource(R.string.setting_keep_screen_on),
                    checked = settings.keepScreenOn,
                    testTag = "keep_screen_on_switch",
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(keepScreenOn = enabled) }
                    },
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Appearance section
            SectionHeader(stringResource(R.string.settings_section_appearance))
            SettingsGroupCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.setting_theme),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val themeModes = listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                        ThemeMode.LIGHT to stringResource(R.string.theme_light),
                        ThemeMode.DARK to stringResource(R.string.theme_dark),
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        themeModes.forEachIndexed { index, (mode, label) ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = themeModes.size,
                                ),
                                modifier = Modifier.testTag("theme_${mode.name.lowercase()}_button"),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    GroupDivider()
                    ToggleRow(
                        title = stringResource(R.string.setting_dynamic_color),
                        subtitle = stringResource(R.string.setting_dynamic_color_subtitle),
                        checked = settings.dynamicColor,
                        testTag = "dynamic_color_switch",
                        onCheckedChange = { enabled ->
                            onUpdateSettings { it.copy(dynamicColor = enabled) }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Today summary section
            SectionHeader(stringResource(R.string.settings_section_today))
            SettingsGroupCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.today_minutes_summary,
                            todayStats.completedSessions,
                            todayStats.focusedMinutes,
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onResetToday,
                        enabled = todayStats.completedSessions > 0 || todayStats.focusedMinutes > 0,
                        modifier = Modifier.testTag("reset_today_button"),
                    ) {
                        Text(text = stringResource(R.string.action_reset_today))
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Account section
            SectionHeader(stringResource(R.string.settings_section_account))
            SettingsGroupCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = userEmail ?: stringResource(R.string.auth_signed_in_account),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                    ) {
                        Text(text = stringResource(R.string.action_sign_out))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(
                    onClick = onRestoreDefaults,
                    modifier = Modifier.testTag("restore_defaults_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Text(text = stringResource(R.string.action_restore_defaults))
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsGroupCard(
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}

@Composable
private fun DurationSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    testTag: String,
    onValueChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

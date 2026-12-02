package com.example.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyProgress
import com.example.data.DateKeyUtils
import com.example.ui.ProgressSyncState

@Composable
fun StatsScreen(
    syncState: ProgressSyncState,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { DateKeyUtils.today() }
    var selectedYear by remember { mutableIntStateOf(today.year) }
    var selectedMonth by remember { mutableIntStateOf(today.month) }
    var selectedDateKey by remember { mutableStateOf(today.dateKey) }

    val progressList = when (syncState) {
        is ProgressSyncState.Success -> syncState.items
        else -> emptyList()
    }
    val progressByDate = remember(progressList) {
        progressList.associateBy { it.dateKey.ifBlank { it.id } }
    }
    val yearSummary = remember(selectedYear, progressByDate) {
        StatsCalculator.computeYearSummary(selectedYear, progressByDate)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stats_scroll_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.stats_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FilledTonalIconButton(
                        onClick = onOpenSettings,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stats_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                }
            }

            if (syncState is ProgressSyncState.Loading) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(strokeWidth = 3.dp)
                    }
                }
            }

            if (syncState is ProgressSyncState.Error) {
                item(key = "error") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = syncState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }

            // Hero summary tiles
            item(key = "summary_tiles") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryMetricTile(
                        icon = Icons.Outlined.Schedule,
                        value = formatMinutesCompact(yearSummary.totalMinutes),
                        label = stringResource(R.string.stats_tile_focused),
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetricTile(
                        icon = Icons.Outlined.Loop,
                        value = yearSummary.totalCycles.toString(),
                        label = stringResource(R.string.stats_tile_cycles),
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetricTile(
                        icon = Icons.Outlined.LocalFireDepartment,
                        value = stringResource(R.string.stats_streak_days, yearSummary.currentStreak),
                        label = stringResource(R.string.stats_tile_streak, yearSummary.longestStreak),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (syncState is ProgressSyncState.Success && progressList.isEmpty()) {
                item(key = "empty_tip") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.stats_empty_tip),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            // 1. LeetCode-style calendar heatmap (day / month / year)
            item(key = "heatmap") {
                ActivityHeatmapCard(
                    selectedYear = selectedYear,
                    currentYear = today.year,
                    selectedDateKey = selectedDateKey,
                    progressByDate = progressByDate,
                    onSelectYear = { newYear ->
                        selectedYear = newYear
                        if (newYear == today.year) {
                            selectedDateKey = today.dateKey
                            selectedMonth = today.month
                        } else {
                            selectedMonth = 1
                            selectedDateKey = "$newYear-01-01"
                        }
                    },
                    onSelectDate = { dateKey ->
                        selectedDateKey = dateKey
                        val month = dateKey.split("-").getOrNull(1)?.toIntOrNull()
                        if (month != null && month in 1..12) {
                            selectedMonth = month
                        }
                    },
                )
            }

            // 2. Weekly & Monthly Cycle Charts
            item(key = "charts") {
                CycleChartsSection(
                    selectedYear = selectedYear,
                    selectedMonth = selectedMonth,
                    currentYear = today.year,
                    currentMonth = today.month,
                    progressByDate = progressByDate,
                    onChangeMonth = { newYear, newMonth ->
                        selectedYear = newYear
                        selectedMonth = newMonth
                    },
                )
            }

            item(key = "bottom_space") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    icon: ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

private fun formatMinutesCompact(totalMinutes: Int): String {
    if (totalMinutes < 60) return "${totalMinutes}m"
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
}

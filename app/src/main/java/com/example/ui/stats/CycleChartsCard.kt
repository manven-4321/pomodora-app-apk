package com.example.ui.stats

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyProgress

private enum class MonthlyGranularity {
    BY_WEEK,
    BY_MONTH,
}

@Composable
fun CycleChartsSection(
    selectedYear: Int,
    selectedMonth: Int,
    currentYear: Int,
    currentMonth: Int,
    progressByDate: Map<String, DailyProgress>,
    onChangeMonth: (year: Int, month: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var metric by remember { mutableStateOf(StatsMetric.SESSIONS) }
    var weekOffset by remember { mutableIntStateOf(0) }
    var monthlyMode by remember { mutableStateOf(MonthlyGranularity.BY_WEEK) }

    val weeklyData = remember(weekOffset, progressByDate) {
        StatsCalculator.buildWeeklyChart(weekOffset, progressByDate)
    }

    val monthlyEntries = remember(monthlyMode, selectedYear, selectedMonth, progressByDate) {
        when (monthlyMode) {
            MonthlyGranularity.BY_WEEK ->
                StatsCalculator.buildMonthWeeksChart(selectedYear, selectedMonth, progressByDate)
            MonthlyGranularity.BY_MONTH ->
                StatsCalculator.buildYearMonthsChart(selectedYear, progressByDate)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Minimal metric filter chips: Focus / Cycles / Minutes
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val metrics = listOf(
                StatsMetric.SESSIONS to R.string.stats_metric_sessions,
                StatsMetric.CYCLES to R.string.stats_metric_cycles,
                StatsMetric.MINUTES to R.string.stats_metric_minutes,
            )
            metrics.forEach { (item, labelRes) ->
                FilterChip(
                    selected = metric == item,
                    onClick = { metric = item },
                    label = {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    border = null,
                    modifier = Modifier.testTag("metric_chip_${item.name.lowercase()}"),
                )
            }
        }

        // 1. Weekly Chart Card (Day-by-day within week)
        WeeklyChartCard(
            weeklyData = weeklyData,
            metric = metric,
            canGoNextWeek = weekOffset < 0,
            onPrevWeek = { weekOffset -= 1 },
            onNextWeek = { if (weekOffset < 0) weekOffset += 1 },
        )

        // 2. Monthly Chart Card (Week-by-week in month OR Month-by-month in year)
        MonthlyChartCard(
            selectedYear = selectedYear,
            selectedMonth = selectedMonth,
            currentYear = currentYear,
            currentMonth = currentMonth,
            monthlyMode = monthlyMode,
            entries = monthlyEntries,
            metric = metric,
            onChangeGranularity = { monthlyMode = it },
            onPrevMonth = {
                val (prevY, prevM) = if (selectedMonth == 1) (selectedYear - 1) to 12 else selectedYear to (selectedMonth - 1)
                if (prevY >= 2020) onChangeMonth(prevY, prevM)
            },
            onNextMonth = {
                val (nextY, nextM) = if (selectedMonth == 12) (selectedYear + 1) to 1 else selectedYear to (selectedMonth + 1)
                val isBeforeOrCurrent = nextY < currentYear || (nextY == currentYear && nextM <= currentMonth)
                if (isBeforeOrCurrent) onChangeMonth(nextY, nextM)
            },
        )
    }
}

@Composable
private fun WeeklyChartCard(
    weeklyData: WeeklyChartData,
    metric: StatsMetric,
    canGoNextWeek: Boolean,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
) {
    var selectedEntryId by remember(weeklyData) {
        mutableStateOf(
            weeklyData.entries.firstOrNull { it.isCurrent }?.id
                ?: weeklyData.entries.maxByOrNull { it.valueFor(metric) }?.id
                ?: weeklyData.entries.lastOrNull()?.id
        )
    }
    val selectedEntry = weeklyData.entries.firstOrNull { it.id == selectedEntryId }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weekly_chart_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.stats_weekly_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.stats_chart_totals,
                            weeklyData.totalSessions,
                            weeklyData.totalCycles,
                            weeklyData.totalMinutes,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onPrevWeek,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("weekly_prev_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.stats_prev_week),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = weeklyData.rangeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        IconButton(
                            onClick = onNextWeek,
                            enabled = canGoNextWeek,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("weekly_next_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.stats_next_week),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            ExpressiveBarChart(
                entries = weeklyData.entries,
                metric = metric,
                selectedId = selectedEntryId,
                accentColor = MaterialTheme.colorScheme.primary,
                mutedAccentColor = MaterialTheme.colorScheme.primaryContainer,
                onSelect = { selectedEntryId = it },
            )

            if (selectedEntry != null) {
                Spacer(modifier = Modifier.height(14.dp))
                SelectedBarPill(
                    entry = selectedEntry,
                    accentColor = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun MonthlyChartCard(
    selectedYear: Int,
    selectedMonth: Int,
    currentYear: Int,
    currentMonth: Int,
    monthlyMode: MonthlyGranularity,
    entries: List<BarEntry>,
    metric: StatsMetric,
    onChangeGranularity: (MonthlyGranularity) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    var selectedEntryId by remember(entries) {
        mutableStateOf(
            entries.firstOrNull { it.isCurrent }?.id
                ?: entries.maxByOrNull { it.valueFor(metric) }?.id
                ?: entries.firstOrNull()?.id
        )
    }
    val selectedEntry = entries.firstOrNull { it.id == selectedEntryId }

    val totalSessions = remember(entries) { entries.sumOf { it.sessions } }
    val totalCycles = remember(entries) { entries.sumOf { it.cycles } }
    val totalMinutes = remember(entries) { entries.sumOf { it.minutes } }
    val canGoNextMonth = selectedYear < currentYear ||
        (selectedYear == currentYear && selectedMonth < currentMonth)

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monthly_chart_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.stats_monthly_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.stats_chart_totals,
                            totalSessions,
                            totalCycles,
                            totalMinutes,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (monthlyMode == MonthlyGranularity.BY_WEEK) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onPrevMonth,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("monthly_prev_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.stats_prev_month),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = "${StatsCalculator.monthShortName(selectedMonth)} $selectedYear",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            IconButton(
                                onClick = onNextMonth,
                                enabled = canGoNextMonth,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("monthly_next_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.stats_next_month),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = selectedYear.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = monthlyMode == MonthlyGranularity.BY_WEEK,
                    onClick = { onChangeGranularity(MonthlyGranularity.BY_WEEK) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("monthly_weeks_tab"),
                ) {
                    Text(
                        text = stringResource(R.string.stats_by_weeks),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                SegmentedButton(
                    selected = monthlyMode == MonthlyGranularity.BY_MONTH,
                    onClick = { onChangeGranularity(MonthlyGranularity.BY_MONTH) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("monthly_months_tab"),
                ) {
                    Text(
                        text = stringResource(R.string.stats_by_months),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            ExpressiveBarChart(
                entries = entries,
                metric = metric,
                selectedId = selectedEntryId,
                accentColor = MaterialTheme.colorScheme.tertiary,
                mutedAccentColor = MaterialTheme.colorScheme.tertiaryContainer,
                onSelect = { selectedEntryId = it },
            )

            if (selectedEntry != null) {
                Spacer(modifier = Modifier.height(14.dp))
                SelectedBarPill(
                    entry = selectedEntry,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

@Composable
private fun ExpressiveBarChart(
    entries: List<BarEntry>,
    metric: StatsMetric,
    selectedId: String?,
    accentColor: Color,
    mutedAccentColor: Color,
    onSelect: (String) -> Unit,
) {
    val maxVal = remember(entries, metric) {
        entries.maxOfOrNull { it.valueFor(metric) }?.coerceAtLeast(1) ?: 1
    }
    val emptyTrack = MaterialTheme.colorScheme.surfaceContainerHighest
    val barSpacing = if (entries.size > 8) 4.dp else 10.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp),
        horizontalArrangement = Arrangement.spacedBy(barSpacing),
        verticalAlignment = Alignment.Bottom,
    ) {
        entries.forEach { entry ->
            val value = entry.valueFor(metric)
            val targetFraction = if (value <= 0) 0.06f else (value.toFloat() / maxVal.toFloat()).coerceIn(0.12f, 1f)
            val animatedFraction by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "bar_height_${entry.id}",
            )

            val isSelected = entry.id == selectedId
            val barColor = when {
                value <= 0 -> emptyTrack
                isSelected || entry.isCurrent -> accentColor
                else -> mutedAccentColor
            }
            val desc = "${entry.detailLabel}: $value"

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(entry.id) }
                    .semantics { contentDescription = desc },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                // Value badge above bar when active and selected or space allows
                Box(
                    modifier = Modifier.height(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (value > 0 && (entries.size <= 7 || isSelected)) {
                        Text(
                            text = value.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (entries.size > 8) 0.82f else 0.72f)
                            .fillMaxHeight(animatedFraction)
                            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                            .background(barColor),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected || entry.isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected || entry.isCurrent) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SelectedBarPill(
    entry: BarEntry,
    accentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = entry.detailLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.stats_day_breakdown,
                    entry.sessions,
                    entry.cycles,
                    entry.minutes,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = if (entry.sessions > 0) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

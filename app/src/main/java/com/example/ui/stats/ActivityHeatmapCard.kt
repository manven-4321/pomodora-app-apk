package com.example.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyProgress
import com.example.data.DateKeyUtils

@Composable
fun ActivityHeatmapCard(
    selectedYear: Int,
    currentYear: Int,
    selectedDateKey: String,
    progressByDate: Map<String, DailyProgress>,
    onSelectYear: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val columns = remember(selectedYear, progressByDate) {
        StatsCalculator.buildYearHeatmap(selectedYear, progressByDate)
    }
    val yearSummary = remember(selectedYear, progressByDate) {
        StatsCalculator.computeYearSummary(selectedYear, progressByDate)
    }

    val selectedParts = remember(selectedDateKey) {
        val parts = selectedDateKey.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: selectedYear
        val m = parts.getOrNull(1)?.toIntOrNull() ?: DateKeyUtils.today().month
        y to m
    }
    val selectedMonthSummary = remember(selectedParts, progressByDate) {
        StatsCalculator.computeMonthSummary(selectedParts.first, selectedParts.second, progressByDate)
    }
    val selectedDayProgress = progressByDate[selectedDateKey]

    val scrollState = rememberScrollState()
    val density = LocalDensity.current

    // Scroll heatmap so today's month is visible on first load of the current year
    LaunchedEffect(selectedYear, columns.size) {
        if (selectedYear == currentYear) {
            val todayColIndex = columns.indexOfFirst { col -> col.days.any { it.isToday } }
            if (todayColIndex > 0) {
                val pxPerCol = with(density) { 16.dp.toPx() }
                val target = ((todayColIndex - 12).coerceAtLeast(0) * pxPerCol).toInt()
                scrollState.scrollTo(target)
            }
        } else {
            scrollState.scrollTo(0)
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val emptyCell = MaterialTheme.colorScheme.surfaceContainerHighest
    val levelColors = remember(primary, emptyCell) {
        listOf(
            emptyCell,
            primary.copy(alpha = 0.26f),
            primary.copy(alpha = 0.50f),
            primary.copy(alpha = 0.74f),
            primary,
        )
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("activity_heatmap_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            // Header row: title + year switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.stats_activity_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.stats_year_active_summary,
                            yearSummary.totalSessions,
                            yearSummary.activeDays,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Year selector pill
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = { onSelectYear((selectedYear - 1).coerceAtLeast(2020)) },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("heatmap_prev_year_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.stats_prev_year),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = selectedYear.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("heatmap_year_label"),
                        )
                        IconButton(
                            onClick = { onSelectYear((selectedYear + 1).coerceAtMost(currentYear)) },
                            enabled = selectedYear < currentYear,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("heatmap_next_year_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.stats_next_year),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // LeetCode-style contribution grid with sticky weekday labels
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                // Sticky Mon/Wed/Fri axis
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(top = 20.dp, end = 8.dp),
                ) {
                    val dayLabels = listOf("M", "", "W", "", "F", "", "S")
                    dayLabels.forEach { label ->
                        Box(
                            modifier = Modifier.height(13.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (label.isNotEmpty()) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Scrollable 52/53-week matrix
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    columns.forEach { column ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(17.dp)
                                    .width(13.dp),
                                contentAlignment = Alignment.BottomStart,
                            ) {
                                if (column.monthLabel != null) {
                                    Text(
                                        text = column.monthLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Visible,
                                    )
                                }
                            }

                            column.days.forEach { cell ->
                                HeatmapCellBox(
                                    cell = cell,
                                    isSelected = cell.dateKey == selectedDateKey,
                                    levelColors = levelColors,
                                    onClick = {
                                        if (cell.inYear) {
                                            onSelectDate(cell.dateKey)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Legend row: Less [][][][][] More
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.stats_legend_less),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    levelColors.forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.stats_legend_more),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Selected Day + Selected Month + Selected Year breakdown pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selected_day_detail_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = StatsCalculator.formatReadableDate(selectedDateKey),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val sessions = selectedDayProgress?.focusSessions ?: 0
                        val cycles = selectedDayProgress?.completedCycles ?: 0
                        val mins = selectedDayProgress?.focusMinutes ?: 0
                        Text(
                            text = if (sessions > 0 || mins > 0) {
                                stringResource(R.string.stats_day_breakdown, sessions, cycles, mins)
                            } else {
                                stringResource(R.string.stats_no_sessions_day)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (sessions > 0) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.stats_month_pill_summary,
                                selectedMonthSummary.monthName,
                                selectedMonthSummary.totalSessions,
                                selectedMonthSummary.totalMinutes,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(
                                R.string.stats_year_pill_summary,
                                yearSummary.year,
                                yearSummary.totalMinutes,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapCellBox(
    cell: HeatmapDayCell,
    isSelected: Boolean,
    levelColors: List<Color>,
    onClick: () -> Unit,
) {
    if (!cell.inYear) {
        Spacer(modifier = Modifier.size(13.dp))
        return
    }

    val fillColor = levelColors[cell.intensityLevel.coerceIn(0, levelColors.lastIndex)]
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.onSurface
        cell.isToday -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    val borderWidth = if (isSelected) 1.5.dp else if (cell.isToday) 1.dp else 0.dp
    val desc = "${cell.dateKey}: ${cell.focusSessions} sessions, ${cell.focusMinutes} min"

    Box(
        modifier = Modifier
            .size(13.dp)
            .clip(RoundedCornerShape(3.5.dp))
            .background(if (cell.isFuture && cell.focusSessions == 0) fillColor.copy(alpha = 0.45f) else fillColor)
            .then(
                if (borderWidth > 0.dp) {
                    Modifier.border(borderWidth, borderColor, RoundedCornerShape(3.5.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = desc },
    )
}

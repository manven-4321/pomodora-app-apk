package com.example.ui.stats

import com.example.data.DailyProgress
import com.example.data.DateKeyUtils
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

enum class StatsMetric {
    SESSIONS,
    CYCLES,
    MINUTES,
}

data class HeatmapDayCell(
    val dateKey: String,
    val year: Int,
    val month: Int,
    val dayOfMonth: Int,
    val focusSessions: Int,
    val completedCycles: Int,
    val focusMinutes: Int,
    val intensityLevel: Int,
    val inYear: Boolean,
    val isToday: Boolean,
    val isFuture: Boolean,
)

data class HeatmapWeekColumn(
    val days: List<HeatmapDayCell>,
    val monthLabel: String?,
)

data class BarEntry(
    val id: String,
    val label: String,
    val detailLabel: String,
    val sessions: Int,
    val cycles: Int,
    val minutes: Int,
    val isCurrent: Boolean,
) {
    fun valueFor(metric: StatsMetric): Int = when (metric) {
        StatsMetric.SESSIONS -> sessions
        StatsMetric.CYCLES -> cycles
        StatsMetric.MINUTES -> minutes
    }
}

data class YearSummary(
    val year: Int,
    val totalSessions: Int,
    val totalCycles: Int,
    val totalMinutes: Int,
    val activeDays: Int,
    val currentStreak: Int,
    val longestStreak: Int,
)

data class MonthSummary(
    val year: Int,
    val month: Int,
    val monthName: String,
    val totalSessions: Int,
    val totalCycles: Int,
    val totalMinutes: Int,
    val activeDays: Int,
)

data class WeeklyChartData(
    val rangeLabel: String,
    val entries: List<BarEntry>,
    val totalSessions: Int,
    val totalCycles: Int,
    val totalMinutes: Int,
)

object StatsCalculator {

    private val shortMonths: Array<String> = DateFormatSymbols(Locale.US).shortMonths
    private val shortWeekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    fun monthShortName(month1Based: Int): String {
        return shortMonths.getOrNull((month1Based - 1).coerceIn(0, 11)) ?: ""
    }

    fun formatReadableDate(dateKey: String): String {
        val parts = dateKey.split("-")
        if (parts.size != 3) return dateKey
        val year = parts[0].toIntOrNull() ?: return dateKey
        val month = parts[1].toIntOrNull() ?: return dateKey
        val day = parts[2].toIntOrNull() ?: return dateKey
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
        }
        val dowIndex = calendarDayOfWeekToMonZero(cal.get(Calendar.DAY_OF_WEEK))
        return "${shortWeekdays[dowIndex]}, ${monthShortName(month)} $day, $year"
    }

    fun buildYearHeatmap(
        year: Int,
        progressByDate: Map<String, DailyProgress>,
    ): List<HeatmapWeekColumn> {
        val todayKey = DateKeyUtils.today().dateKey
        val startCal = Calendar.getInstance().apply {
            clear()
            set(year, Calendar.JANUARY, 1)
        }
        val firstDayOffset = calendarDayOfWeekToMonZero(startCal.get(Calendar.DAY_OF_WEEK))
        startCal.add(Calendar.DAY_OF_YEAR, -firstDayOffset)

        val endCal = Calendar.getInstance().apply {
            clear()
            set(year, Calendar.DECEMBER, 31)
        }
        val lastDayOffset = 6 - calendarDayOfWeekToMonZero(endCal.get(Calendar.DAY_OF_WEEK))
        endCal.add(Calendar.DAY_OF_YEAR, lastDayOffset)

        val columns = mutableListOf<HeatmapWeekColumn>()
        var lastLabeledMonth = -1
        val cursor = startCal.clone() as Calendar

        while (!cursor.after(endCal)) {
            val weekDays = ArrayList<HeatmapDayCell>(7)
            var monthLabelForCol: String? = null

            for (row in 0 until 7) {
                val cellYear = cursor.get(Calendar.YEAR)
                val cellMonth = cursor.get(Calendar.MONTH) + 1
                val cellDay = cursor.get(Calendar.DAY_OF_MONTH)
                val inYear = cellYear == year
                val key = String.format(Locale.US, "%04d-%02d-%02d", cellYear, cellMonth, cellDay)
                val entry = progressByDate[key]
                val sessions = entry?.focusSessions ?: 0
                val cycles = entry?.completedCycles ?: 0
                val minutes = entry?.focusMinutes ?: 0

                if (inYear && cellMonth != lastLabeledMonth && (cellDay <= 7 || columns.isEmpty())) {
                    monthLabelForCol = monthShortName(cellMonth)
                    lastLabeledMonth = cellMonth
                }

                weekDays.add(
                    HeatmapDayCell(
                        dateKey = key,
                        year = cellYear,
                        month = cellMonth,
                        dayOfMonth = cellDay,
                        focusSessions = sessions,
                        completedCycles = cycles,
                        focusMinutes = minutes,
                        intensityLevel = intensityFor(sessions),
                        inYear = inYear,
                        isToday = key == todayKey,
                        isFuture = key > todayKey,
                    )
                )
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }

            columns.add(
                HeatmapWeekColumn(
                    days = weekDays,
                    monthLabel = monthLabelForCol,
                )
            )
        }
        return columns
    }

    fun computeYearSummary(
        year: Int,
        progressByDate: Map<String, DailyProgress>,
    ): YearSummary {
        var totalSessions = 0
        var totalCycles = 0
        var totalMinutes = 0
        var activeDays = 0

        progressByDate.values.forEach { item ->
            if (item.year == year && (item.focusSessions > 0 || item.focusMinutes > 0)) {
                totalSessions += item.focusSessions
                totalCycles += item.completedCycles
                totalMinutes += item.focusMinutes
                activeDays++
            }
        }

        val (currentStreak, longestStreak) = computeStreaks(progressByDate)
        return YearSummary(
            year = year,
            totalSessions = totalSessions,
            totalCycles = totalCycles,
            totalMinutes = totalMinutes,
            activeDays = activeDays,
            currentStreak = currentStreak,
            longestStreak = longestStreak,
        )
    }

    fun computeMonthSummary(
        year: Int,
        month: Int,
        progressByDate: Map<String, DailyProgress>,
    ): MonthSummary {
        var totalSessions = 0
        var totalCycles = 0
        var totalMinutes = 0
        var activeDays = 0

        progressByDate.values.forEach { item ->
            if (item.year == year && item.month == month && (item.focusSessions > 0 || item.focusMinutes > 0)) {
                totalSessions += item.focusSessions
                totalCycles += item.completedCycles
                totalMinutes += item.focusMinutes
                activeDays++
            }
        }

        return MonthSummary(
            year = year,
            month = month,
            monthName = monthShortName(month),
            totalSessions = totalSessions,
            totalCycles = totalCycles,
            totalMinutes = totalMinutes,
            activeDays = activeDays,
        )
    }

    fun buildWeeklyChart(
        weekOffset: Int,
        progressByDate: Map<String, DailyProgress>,
    ): WeeklyChartData {
        val todayKey = DateKeyUtils.today().dateKey
        val monday = Calendar.getInstance().apply {
            val offsetFromMon = calendarDayOfWeekToMonZero(get(Calendar.DAY_OF_WEEK))
            add(Calendar.DAY_OF_YEAR, -offsetFromMon + (weekOffset * 7))
        }

        val entries = mutableListOf<BarEntry>()
        var totalSessions = 0
        var totalCycles = 0
        var totalMinutes = 0

        val cursor = monday.clone() as Calendar
        val startMonth = monthShortName(cursor.get(Calendar.MONTH) + 1)
        val startDay = cursor.get(Calendar.DAY_OF_MONTH)

        for (i in 0 until 7) {
            val parts = DateKeyUtils.fromCalendar(cursor)
            val entry = progressByDate[parts.dateKey]
            val sessions = entry?.focusSessions ?: 0
            val cycles = entry?.completedCycles ?: 0
            val minutes = entry?.focusMinutes ?: 0
            totalSessions += sessions
            totalCycles += cycles
            totalMinutes += minutes

            entries.add(
                BarEntry(
                    id = parts.dateKey,
                    label = shortWeekdays[i].first().toString(),
                    detailLabel = "${shortWeekdays[i]}, ${monthShortName(parts.month)} ${parts.dayOfMonth}",
                    sessions = sessions,
                    cycles = cycles,
                    minutes = minutes,
                    isCurrent = parts.dateKey == todayKey,
                )
            )
            cursor.add(Calendar.DAY_OF_YEAR, 1)
        }

        cursor.add(Calendar.DAY_OF_YEAR, -1)
        val endMonth = monthShortName(cursor.get(Calendar.MONTH) + 1)
        val endDay = cursor.get(Calendar.DAY_OF_MONTH)
        val rangeLabel = if (startMonth == endMonth) {
            "$startMonth $startDay – $endDay"
        } else {
            "$startMonth $startDay – $endMonth $endDay"
        }

        return WeeklyChartData(
            rangeLabel = rangeLabel,
            entries = entries,
            totalSessions = totalSessions,
            totalCycles = totalCycles,
            totalMinutes = totalMinutes,
        )
    }

    fun buildMonthWeeksChart(
        year: Int,
        month: Int,
        progressByDate: Map<String, DailyProgress>,
    ): List<BarEntry> {
        val today = DateKeyUtils.today()
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val weekBuckets = Array(5) { IntArray(3) } // [sessions, cycles, minutes]

        for (day in 1..daysInMonth) {
            val bucket = ((day - 1) / 7).coerceIn(0, 4)
            val key = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            val item = progressByDate[key]
            if (item != null) {
                weekBuckets[bucket][0] += item.focusSessions
                weekBuckets[bucket][1] += item.completedCycles
                weekBuckets[bucket][2] += item.focusMinutes
            }
        }

        val currentBucket = if (today.year == year && today.month == month) {
            ((today.dayOfMonth - 1) / 7).coerceIn(0, 4)
        } else {
            -1
        }
        val monthLabel = monthShortName(month)

        return (0 until 5).mapNotNull { idx ->
            val startDay = idx * 7 + 1
            if (startDay > daysInMonth) return@mapNotNull null
            val endDay = minOf((idx + 1) * 7, daysInMonth)
            BarEntry(
                id = "${year}_${month}_w${idx + 1}",
                label = "W${idx + 1}",
                detailLabel = "$monthLabel $startDay–$endDay",
                sessions = weekBuckets[idx][0],
                cycles = weekBuckets[idx][1],
                minutes = weekBuckets[idx][2],
                isCurrent = idx == currentBucket,
            )
        }
    }

    fun buildYearMonthsChart(
        year: Int,
        progressByDate: Map<String, DailyProgress>,
    ): List<BarEntry> {
        val today = DateKeyUtils.today()
        val monthBuckets = Array(12) { IntArray(3) }

        progressByDate.values.forEach { item ->
            if (item.year == year && item.month in 1..12) {
                val idx = item.month - 1
                monthBuckets[idx][0] += item.focusSessions
                monthBuckets[idx][1] += item.completedCycles
                monthBuckets[idx][2] += item.focusMinutes
            }
        }

        return (1..12).map { month ->
            val idx = month - 1
            val shortName = monthShortName(month)
            BarEntry(
                id = "${year}_m$month",
                label = shortName.take(1),
                detailLabel = "$shortName $year",
                sessions = monthBuckets[idx][0],
                cycles = monthBuckets[idx][1],
                minutes = monthBuckets[idx][2],
                isCurrent = today.year == year && today.month == month,
            )
        }
    }

    private fun computeStreaks(progressByDate: Map<String, DailyProgress>): Pair<Int, Int> {
        val activeDates = progressByDate.values
            .filter { it.focusSessions > 0 || it.focusMinutes > 0 }
            .map { it.dateKey }
            .toSortedSet()

        if (activeDates.isEmpty()) return 0 to 0

        // Current streak: count backwards from today (or yesterday if today not started yet)
        val cal = Calendar.getInstance()
        var currentStreak = 0
        val todayKey = DateKeyUtils.fromCalendar(cal).dateKey
        if (!activeDates.contains(todayKey)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        while (activeDates.contains(DateKeyUtils.fromCalendar(cal).dateKey)) {
            currentStreak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        // Longest streak across all recorded history
        var longest = 0
        var run = 0
        var prevEpochDay: Long? = null
        activeDates.forEach { key ->
            val epochDay = parseDateKeyToDayNumber(key) ?: return@forEach
            if (prevEpochDay != null && epochDay == prevEpochDay!! + 1L) {
                run++
            } else {
                run = 1
            }
            if (run > longest) longest = run
            prevEpochDay = epochDay
        }

        return currentStreak to longest
    }

    private fun parseDateKeyToDayNumber(dateKey: String): Long? {
        val parts = dateKey.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        val cal = Calendar.getInstance().apply {
            clear()
            set(y, m - 1, d, 12, 0, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }

    private fun intensityFor(sessions: Int): Int = when {
        sessions <= 0 -> 0
        sessions <= 2 -> 1
        sessions <= 4 -> 2
        sessions <= 7 -> 3
        else -> 4
    }

    private fun calendarDayOfWeekToMonZero(calDayOfWeek: Int): Int = when (calDayOfWeek) {
        Calendar.MONDAY -> 0
        Calendar.TUESDAY -> 1
        Calendar.WEDNESDAY -> 2
        Calendar.THURSDAY -> 3
        Calendar.FRIDAY -> 4
        Calendar.SATURDAY -> 5
        Calendar.SUNDAY -> 6
        else -> 0
    }
}

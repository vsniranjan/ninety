package com.niranjan.ninety.ui.calendar

import com.niranjan.ninety.ui.designsystem.LocalIslandInset
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.*
import com.niranjan.ninety.ui.designsystem.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niranjan.ninety.R
import com.niranjan.ninety.data.DaySummary
import com.niranjan.ninety.domain.DayKind
import com.niranjan.ninety.ui.collegeWeekdays
import com.niranjan.ninety.ui.day.CalendarAttendanceSheet
import com.niranjan.ninety.ui.designsystem.ActionRow
import com.niranjan.ninety.ui.designsystem.ActionIcon
import com.niranjan.ninety.ui.designsystem.BackToTodayButton
import com.niranjan.ninety.ui.designsystem.NinetyCard
import com.niranjan.ninety.ui.designsystem.NinetyDimensions
import com.niranjan.ninety.ui.designsystem.SectionLabel
import com.niranjan.ninety.ui.long
import com.niranjan.ninety.ui.ninetyViewModel
import com.niranjan.ninety.ui.weekdayAndDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

@Composable
fun CalendarScreen(semesterId: UUID, semesterStart: LocalDate, today: LocalDate, onTimetable: () -> Unit, onOpenDay: (LocalDate) -> Unit) {
    val model = ninetyViewModel<CalendarViewModel>(key = "calendar-$semesterId-$semesterStart-$today") {
        CalendarViewModel(it.repository, semesterId, semesterStart, today)
    }
    val month by model.month.collectAsStateWithLifecycle()
    val days by model.summaries.collectAsStateWithLifecycle()
    val incomplete by model.incomplete.collectAsStateWithLifecycle()
    val byDate = days.associateBy { it.date }
    var selectedEpochDay by rememberSaveable(semesterId) { mutableStateOf<Long?>(null) }
    var direction by remember { mutableIntStateOf(0) }
    val feedback = LocalHaptics.current
    val openAttendance: (LocalDate) -> Unit = { selectedEpochDay = it.toEpochDay() }

    Column {
        Column {
            Row(Modifier.fillMaxWidth().padding(horizontal = Metrics.gap24, vertical = Metrics.gap4),
                verticalAlignment = Alignment.CenterVertically) {
                Text(monthLabel(month), style = TypeTokens.title, modifier = Modifier.weight(1f))
                ActionIcon(R.drawable.ic_back, stringResource(R.string.previous_month), { direction = -1; model.moveMonth(-1) },
                    modifier = Modifier.testTag("month_prev"), enabled = month > YearMonth.from(semesterStart), feedback = Haptic.DaySelect)
                Spacer(Modifier.width(Metrics.gap12))
                ActionIcon(R.drawable.ic_forward, stringResource(R.string.next_month), { direction = 1; model.moveMonth(1) },
                    modifier = Modifier.testTag("month_next"), feedback = Haptic.DaySelect)
            }
            if (month != YearMonth.from(today) && today >= semesterStart) {
                Box(Modifier.fillMaxWidth().padding(horizontal = Metrics.gap24), contentAlignment = Alignment.Center) {
                    BackToTodayButton(onClick = { model.showToday(today) }, modifier = Modifier.testTag("calendar_today"))
                }
            }
        }
        val listState = tabListState()
        LazyColumn(Modifier.fillMaxSize().topFade(listState).testTag("calendar_list"),
            state = listState,
            contentPadding = PaddingValues(top = Metrics.gap12, bottom = Metrics.gap12 + LocalIslandInset.current),
            verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                Box(Modifier.pageEntry(month, direction)) {
                    MonthGrid(month, byDate, today, semesterStart) { date ->
                        feedback.play(Haptic.DaySelect)
                        openAttendance(date)
                    }
                }
                CalendarLegend()
            }
        }

        item(key = "timetable") {
            ActionRow(R.drawable.ic_clock, stringResource(R.string.timetable), onTimetable,
                modifier = Modifier.padding(horizontal = SpaceTokens.screenX).testTag("calendar_timetable"),
                showChevron = true)
        }

        if (incomplete.isNotEmpty()) {
            item {
                SectionLabel(stringResource(R.string.past_days_not_marked,
                    pluralStringResource(R.plurals.day_count, incomplete.size, incomplete.size)),
                    Modifier.padding(horizontal = Metrics.gap24))
            }
            items(incomplete, key = { it.date.toEpochDay() }) { day ->
                val unmarked = day.total - day.recorded
                ActionRow(R.drawable.ic_calendar, day.date.weekdayAndDate(), { openAttendance(day.date) },
                    modifier = Modifier.padding(horizontal = Metrics.gap24), showChevron = true,
                    supportingText = pluralStringResource(R.plurals.course_unmarked_periods, unmarked, unmarked))
            }
        }
        item { Spacer(Modifier.height(Metrics.gap24)) }
    }

    }
    selectedEpochDay?.let { epochDay ->
        val date = LocalDate.ofEpochDay(epochDay)
        CalendarAttendanceSheet(semesterId, date,
            onDismiss = { selectedEpochDay = null },
            onOpenFullDay = {
                selectedEpochDay = null
                onOpenDay(date)
            })
    }
}

private fun monthLabel(month: YearMonth): String =
    "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}"

@Composable
private fun MonthGrid(month: YearMonth, days: Map<LocalDate, DaySummary>, today: LocalDate, semesterStart: LocalDate, onOpenDay: (LocalDate) -> Unit) {
    val first = month.atDay(1)
    val lead = (first.dayOfWeek.value - DayOfWeek.MONDAY.value)
    val cells = buildList<LocalDate?> {
        repeat(lead) { add(null) }
        (1..month.lengthOfMonth()).forEach { add(month.atDay(it)) }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = SpaceTokens.screenX)) {
        val gridWidth = maxOf(maxWidth, SizeTokens.touchMin * 7)
        Box(if (gridWidth > maxWidth) Modifier.horizontalScroll(rememberScrollState()) else Modifier) {
            NinetyCard(Modifier.width(gridWidth)) {
                Column(Modifier.padding(vertical = Metrics.gap16, horizontal = Metrics.gap12)) {
                    Row(Modifier.fillMaxWidth()) {
                        (collegeWeekdays() + listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)).forEach { day ->
                            Text(day.getDisplayName(TextStyle.NARROW, LocalLocale.current.platformLocale),
                                Modifier.weight(1f), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(Metrics.gap8))
                    cells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { date ->
                                Box(Modifier.weight(1f).height(SizeTokens.calendarDay), contentAlignment = Alignment.Center) {
                                    if (date != null) DayCell(date, days[date], today, date >= semesterStart, onOpenDay)
                                }
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

private enum class CalendarMark { MARKED, INCOMPLETE, HOLIDAY, DIFFERENT_TIMETABLE }

@Composable
private fun CalendarLegend() {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = Metrics.gap24),
        maxItemsInEachRow = 2,
        horizontalArrangement = Arrangement.spacedBy(Metrics.gap12),
        verticalArrangement = Arrangement.spacedBy(Metrics.gap12),
    ) {
        for ((mark, label) in listOf(
            CalendarMark.MARKED to R.string.calendar_marked,
            CalendarMark.INCOMPLETE to R.string.calendar_incomplete,
            CalendarMark.HOLIDAY to R.string.holiday,
            CalendarMark.DIFFERENT_TIMETABLE to R.string.calendar_different_timetable,
        )) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Metrics.gap6),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(Metrics.gap16), contentAlignment = Alignment.Center) {
                    CalendarMarker(mark, markColor(mark), Modifier.fillMaxSize())
                }
                Text(stringResource(label), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun markColor(mark: CalendarMark): Color = when (mark) {
    CalendarMark.MARKED -> MaterialTheme.colorScheme.primary
    CalendarMark.INCOMPLETE -> LocalPalette.current.warn
    CalendarMark.DIFFERENT_TIMETABLE -> LocalPalette.current.accent
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun CalendarMarker(mark: CalendarMark, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Metrics.markerStroke.toPx()
        val diameter = size.minDimension - stroke
        val origin = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
        val bounds = Size(diameter, diameter)
        val segments = when (mark) {
            CalendarMark.MARKED -> 1
            CalendarMark.INCOMPLETE -> 4
            CalendarMark.HOLIDAY -> 12
            CalendarMark.DIFFERENT_TIMETABLE -> 2
        }
        val step = 360f / segments
        val sweep = if (segments == 1) step else step * .65f
        repeat(segments) { segment ->
            drawArc(color, -90f + segment * step, sweep, false,
                topLeft = origin, size = bounds, style = Stroke(stroke))
        }
    }
}


@Composable
internal fun DayCell(date: LocalDate, summary: DaySummary?, today: LocalDate, enabled: Boolean, onOpenDay: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val weekend = date.dayOfWeek in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    val holiday = summary?.holiday == true
    val differentTimetable = summary != null && summary.kind != DayKind.REGULAR
    val isToday = enabled && date == today
    val mark = when {
        holiday -> CalendarMark.HOLIDAY
        summary?.complete == true -> CalendarMark.MARKED
        summary?.incomplete == true -> CalendarMark.INCOMPLETE
        else -> null
    }
    val status = stringResource(when (mark) {
        CalendarMark.HOLIDAY -> R.string.holiday
        CalendarMark.MARKED -> R.string.all_periods_marked
        CalendarMark.INCOMPLETE -> R.string.periods_not_marked
        else -> if (weekend) R.string.weekend else R.string.no_marked_periods
    })
    val description = if (!enabled) stringResource(R.string.before_semester_start) else if (differentTimetable) {
        stringResource(R.string.calendar_status_with_timetable, status)
    } else status
    Box(
        Modifier.size(SizeTokens.touchMin, SizeTokens.calendarDay)
            .clickable(enabled = enabled, role = Role.Button) { onOpenDay(date) }
            .testTag("day_cell_$date").semantics {
                contentDescription = date.long()
                stateDescription = description
                selected = isToday
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(SizeTokens.calendarNumber)
            .neumorphic(if (isToday) Depth.R1 else Depth.Flat, CircleShape), contentAlignment = Alignment.Center) {
            Text(date.dayOfMonth.toString(), style = TypeTokens.bodyStrong,
                color = when { !enabled -> colors.onSurfaceVariant; isToday -> colors.primary; else -> colors.onSurface })
        }
        if (mark != null) CalendarMarker(mark, markColor(mark),
            Modifier.size(SizeTokens.calendarNumber))
        if (differentTimetable) {
            CalendarMarker(CalendarMark.DIFFERENT_TIMETABLE,
                markColor(CalendarMark.DIFFERENT_TIMETABLE), Modifier.size(SizeTokens.touchMin))
        }
    }
}

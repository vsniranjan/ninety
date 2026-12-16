package com.niranjan.ninety.ui.day

import com.niranjan.ninety.ui.designsystem.Metrics
import com.niranjan.ninety.ui.designsystem.SpaceTokens
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import com.niranjan.ninety.ui.designsystem.GhostButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.niranjan.ninety.ui.designsystem.Haptic
import androidx.compose.ui.platform.LocalDensity
import com.niranjan.ninety.ui.designsystem.LocalHaptics
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niranjan.ninety.R
import com.niranjan.ninety.data.DayView
import com.niranjan.ninety.data.SessionView
import com.niranjan.ninety.domain.AttendanceOutcome
import com.niranjan.ninety.domain.PeriodTimes
import com.niranjan.ninety.ui.designsystem.ActionIcon
import com.niranjan.ninety.ui.designsystem.NinetyDimensions
import com.niranjan.ninety.ui.designsystem.OutcomeChip
import com.niranjan.ninety.ui.displayMessage
import com.niranjan.ninety.ui.long
import com.niranjan.ninety.ui.ninetyViewModel
import com.niranjan.ninety.ui.slotLabel
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarAttendanceSheet(semesterId: UUID, date: LocalDate,
    onDismiss: () -> Unit, onOpenFullDay: () -> Unit) {
    val model = ninetyViewModel<DayViewModel>(key = "calendar-attendance-$semesterId") {
        DayViewModel(it.repository, semesterId, date)
    }
    LaunchedEffect(model, date) {
        model.dismissMessage()
        model.setDate(date)
    }
    val loaded by model.day.collectAsStateWithLifecycle()
    val busy by model.busy.collectAsStateWithLifecycle()
    val message by model.messages.collectAsStateWithLifecycle()
    val haptic = LocalHaptics.current
    val day = loaded?.takeIf { it.date == date }
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val maxHeight = with(LocalDensity.current) { windowHeight.toDp() } * 0.77f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag("calendar_attendance_sheet"),
        shape = NinetyDimensions.sheet,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.48f),
        tonalElevation = Metrics.zero,
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight)
            .padding(start = Metrics.gap24, end = Metrics.gap24, bottom = Metrics.gap16)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = Metrics.gap4)) {
                    Text(date.long(), style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.testTag("calendar_attendance_date").semantics { heading() })
                    val status = when {
                        day == null -> null
                        day.holiday -> stringResource(R.string.holiday_classes)
                        day.future -> stringResource(R.string.mark_future_day)
                        else -> null
                    }
                    if (status != null) Text(status, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                ActionIcon(R.drawable.ic_close, stringResource(R.string.close_attendance_sheet), onDismiss,
                    modifier = Modifier.testTag("calendar_attendance_close"))
            }

            if (day == null) {
                Box(Modifier.fillMaxWidth().padding(vertical = Metrics.gap20), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(Metrics.gap24), strokeWidth = Metrics.focusWidth)
                }
            } else if (!day.holiday) {
                key(date) {
                    AttendanceList(day, busy, Modifier.weight(1f, fill = false), onRecord = { id, outcome ->
                        haptic.play(if (outcome == null) Haptic.Unmark else if (outcome == AttendanceOutcome.PRESENT) Haptic.Present else Haptic.Absent)
                        model.record(id, outcome)
                    })
                }
            }
            message?.let {
                Text(displayMessage(it), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = Metrics.gap4).semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (day != null && day.writable && !day.holiday && day.unrecordedEligible > 0) {
                GhostButton(
                    onClick = {
                        haptic.play(Haptic.BulkMark, day.unrecordedEligible)
                        model.markAllPresent()
                    },
                    enabled = !busy,
                    feedback = null,
                    modifier = Modifier.fillMaxWidth().padding(top = SpaceTokens.itemGap).heightIn(min = Metrics.target)
                        .testTag("calendar_mark_all"),
                ) {
                    Icon(painterResource(R.drawable.ic_check_all), contentDescription = null, modifier = Modifier.size(Metrics.gap18))
                    Spacer(Modifier.width(Metrics.gap8))
                    Text(stringResource(R.string.mark_all_present))
                }
            }
            Spacer(Modifier.height(SpaceTokens.itemGap))
            GhostButton(onClick = onOpenFullDay, enabled = !busy,
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = Metrics.target)
                    .testTag("calendar_open_full_day")) {
                Text(stringResource(R.string.open_full_day))
                Spacer(Modifier.width(Metrics.gap4))
                Icon(painterResource(R.drawable.ic_forward), contentDescription = null, modifier = Modifier.size(Metrics.gap16))
            }
        }
    }
}

@Composable
private fun AttendanceList(day: DayView, busy: Boolean, modifier: Modifier, onRecord: (UUID, AttendanceOutcome?) -> Unit) {
    val groups = day.groups.filter { group -> group.cells.any { it.session != null || it.projectedCourseName != null } }
    if (groups.isEmpty() && day.extras.isEmpty()) {
        Text(stringResource(R.string.no_timetable_classes), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = Metrics.gap12))
        return
    }

    LazyColumn(modifier.fillMaxWidth().padding(top = Metrics.gap8), verticalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
        items(groups, key = { it.cells.first().slot }) { group ->
            val name = group.cells.firstNotNullOf { it.session?.courseName ?: it.projectedCourseName }
            Column(verticalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
                if (group.grouped) {
                    Text(name, style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = Metrics.gap4))
                }
                group.cells.forEach { cell ->
                    if (cell.session != null || cell.projectedCourseName != null) {
                        AttendancePeriod(
                            course = name, caption = "${slotLabel(cell.slot)} · ${PeriodTimes.label(cell.startMinute)}",
                            session = cell.session, showCourse = !group.grouped, writable = day.writable,
                            busy = busy, onRecord = onRecord,
                        )
                    }
                }
            }
        }
        items(day.extras, key = { it.id.toString() }) { session ->
            AttendancePeriod(
                course = session.courseName,
                caption = "${stringResource(R.string.extra)} · ${PeriodTimes.label(session.startMinute)}",
                session = session, showCourse = true, writable = day.writable, busy = busy, onRecord = onRecord,
            )
        }
    }
}

@Composable
private fun AttendancePeriod(course: String, caption: String, session: SessionView?, showCourse: Boolean,
    writable: Boolean, busy: Boolean, onRecord: (UUID, AttendanceOutcome?) -> Unit) {
    BoxWithConstraints {
        val compact = maxWidth < Metrics.compactAttendance * LocalDensity.current.fontScale
        Row(Modifier.fillMaxWidth().heightIn(min = Metrics.target),
            horizontalArrangement = Arrangement.spacedBy(Metrics.gap8), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (showCourse) Text(course, style = MaterialTheme.typography.titleMedium)
                Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (session != null) {
                if (writable && session.loggable && session.counting && session.outcome != AttendanceOutcome.DUTY_LEAVE) {
                    val identity = "$course · ${slotLabel(session.slot)}"
                    MarkControl(session.outcome, enabled = !busy, compact = compact,
                        tag = "calendar_period_${session.id}",
                        presentAction = stringResource(R.string.mark_present_for, identity),
                        absentAction = stringResource(R.string.mark_absent_for, identity),
                        onMark = { onRecord(session.id, it.takeUnless { mark -> mark == session.outcome }) })
                } else if (session.recorded || !session.loggable || !session.counting) {
                    OutcomeChip(session.outcome, cancelled = session.cancelled, counting = session.counting)
                }
            }
        }
    }
}

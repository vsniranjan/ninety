package com.niranjan.ninety

import android.os.Bundle
import com.niranjan.ninety.data.*
import com.niranjan.ninety.domain.*
import com.niranjan.ninety.ui.day.GroupCard
import com.niranjan.ninety.ui.day.LocalLive
import com.niranjan.ninety.ui.calendar.DayCell
import java.time.LocalDate
import java.util.UUID
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.niranjan.ninety.domain.AttendanceOutcome
import com.niranjan.ninety.ui.day.MarkControl
import com.niranjan.ninety.ui.designsystem.*
import kotlinx.coroutines.launch

class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var mode by rememberSaveable { mutableIntStateOf(0) }
            var haptics by rememberSaveable { mutableStateOf(intent.getBooleanExtra("haptics", false)) }
            NinetyTheme(if (mode == 0) isSystemInDarkTheme() else mode == 2, haptics) {
                val host = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val service = LocalHaptics.current
                var overlay by rememberSaveable { mutableStateOf("") }
                var name by rememberSaveable { mutableStateOf("Operating Systems") }
                var tab by rememberSaveable { mutableIntStateOf(0) }
                val close = { overlay = "" }
                Scaffold(snackbarHost = { NinetySnackbarHost(host) }) { insets ->
                    Column(Modifier.padding(insets).verticalScroll(rememberScrollState()).padding(SpaceTokens.screenX),
                        verticalArrangement = Arrangement.spacedBy(SpaceTokens.sectionGap)) {
                        Text("Component gallery", style = TypeTokens.title)
                        Segments(listOf("System", "Light", "Dark"), mode) { mode = it }
                        SettingSwitch("Haptics", haptics) { haptics = it }
                        SettingSwitch("Disabled", true, enabled = false) {}
                        Depth.entries.chunked(3).forEach { levels ->
                            Row(horizontalArrangement = Arrangement.spacedBy(SpaceTokens.itemGap)) {
                                levels.forEach { level ->
                                    Text(level.name, Modifier.weight(1f).neumorphic(level).padding(SpaceTokens.sectionGap))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(SpaceTokens.itemGap)) {
                            ActionIcon(R.drawable.ic_add, "Add", { overlay = "Dialog" })
                            ActionIcon(R.drawable.ic_add, "Disabled", {}, enabled = false)
                            GhostButton({}, enabled = false) { Text("Disabled") }
                        }
                        AttendanceOutcome.entries.forEach { initial ->
                            var mark by remember { mutableStateOf(initial) }
                            Row(horizontalArrangement = Arrangement.spacedBy(SpaceTokens.itemGap)) {
                                Text(initial.name.lowercase(), Modifier.weight(1f))
                                MarkControl(mark, initial != AttendanceOutcome.DUTY_LEAVE, false, initial.name,
                                    "Present", "Absent") {
                                    mark = if (mark == it) AttendanceOutcome.UNRECORDED else it
                                    service.play(when (mark) {
                                        AttendanceOutcome.PRESENT -> Haptic.Present
                                        AttendanceOutcome.ABSENT -> Haptic.Absent
                                        else -> Haptic.Unmark
                                    })
                                }
                            }
                        }
                        GhostButton({}, loading = true) { Text("Loading") }
                        Row(horizontalArrangement = Arrangement.spacedBy(SpaceTokens.itemGap)) {
                            SoftBadge(false)
                            SoftBadge(true)
                            SoftBadge(false, absent = true)
                        }
                        GalleryClasses { overlay = "Sheet" }
                        GalleryDays()
                        PeriodProgress(2, 6)
                        AttendanceBar(10, 10)
                        AttendanceBar(6, 10)
                        AttendanceBar(0, 0)
                        Segments(listOf("Today", "Courses", "Calendar", "Settings"), tab,
                            icons = listOf(R.drawable.ic_today, R.drawable.ic_courses, R.drawable.ic_calendar, R.drawable.ic_settings)) { tab = it }
                        NinetyTextField(name, { name = it }, label = { Text("Course name") }, isError = name.isBlank(),
                            supportingText = { if (name.isBlank()) Text("Name is required") })
                        NinetyTextField("Disabled", {}, enabled = false)
                        var choice by remember { mutableStateOf("a") }
                        ChoiceRow(listOf("a" to "Theory", "b" to "Lab"), choice, { choice = it })
                        for (title in listOf("Dialog", "Sheet", "Menu", "Time", "Date", "Snackbar")) {
                            Box {
                                ActionRow(R.drawable.ic_info, title, {
                                    if (title == "Snackbar") scope.launch { host.showSnackbar("Marked 3 present", "Undo") }
                                    else overlay = title
                                })
                                if (title == "Menu") NinetyMenu(overlay == title, close) {
                                    SoftMenuItem(text = { Text("Menu item") }, onClick = close)
                                }
                            }
                        }
                        EmptyState("No courses yet", actionLabel = "Add course", onAction = { overlay = "Dialog" })
                    }
                }
                when (overlay) {
                    "Dialog" -> ConfirmDialog("Delete course?", "Sample only", "Delete", true, close, close)
                    "Sheet" -> SoftSheet("Operating Systems", close) { ActionRow(R.drawable.ic_check, "Done", close) }
                    "Time" -> TimeWheel("Reminder time", 1140, close) { close() }
                    "Date" -> NinetyDatePicker(java.time.LocalDate.now(), { close() }, close)
                }
            }
        }
    }
}

@Composable
private fun GalleryClasses(open: () -> Unit) {
    val service = LocalHaptics.current
    val course = remember { UUID.randomUUID() }
    val sessions = remember {
        (1..3).map { slot ->
            SessionView(UUID.randomUUID(), LocalDate.now(), course, "Networks Lab", CourseType.LAB,
                null, slot, SessionOrigin.TEMPLATE, true, 480 + slot * 60, 540 + slot * 60,
                false, false, false, AttendanceOutcome.UNRECORDED, 0L)
        }
    }
    var records by remember { mutableStateOf(sessions) }
    val group = SlotGroup(course, records.map { SlotCell(it.slot!!, it.startMinute, it.endMinute, it) })
    CompositionLocalProvider(LocalLive provides true) {
        GroupCard(group, true, false, { open() }, { session, value ->
            val next = if (session.outcome == value) AttendanceOutcome.UNRECORDED else value
            service.play(when (next) {
                AttendanceOutcome.UNRECORDED -> Haptic.Unmark
                AttendanceOutcome.PRESENT -> Haptic.Present
                else -> Haptic.Absent
            })
            records = records.map { if (it.id == session.id) it.copy(outcome = next) else it }
        }, { outcome ->
            service.play(if (outcome == AttendanceOutcome.PRESENT) Haptic.Present else Haptic.Absent)
            records = records.map { if (it.recorded) it else it.copy(outcome = outcome) }
        }, { records = records.map { it.copy(outcome = AttendanceOutcome.DUTY_LEAVE) } })
    }
}

@Composable
private fun GalleryDays() {
    val date = LocalDate.of(2026, 12, 14)
    var selected by remember { mutableStateOf(date) }
    val service = LocalHaptics.current
    FlowRow {
        repeat(6) { index ->
            val day = date.plusDays(index.toLong())
            val summary = DaySummary(day, if (index == 3) DayKind.CUSTOM else DayKind.REGULAR,
                index == 2, null, 1, if (index == 0) 1 else 0, true)
            DayCell(day, if (index < 4) summary else null, selected, index != 5) {
                service.play(Haptic.DaySelect)
                selected = it
            }
        }
    }
}

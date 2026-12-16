package com.niranjan.ninety.ui.courses

import com.niranjan.ninety.ui.designsystem.LocalIslandInset
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import com.niranjan.ninety.ui.designsystem.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import com.niranjan.ninety.ui.designsystem.GhostButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niranjan.ninety.R
import com.niranjan.ninety.data.CourseInput
import com.niranjan.ninety.data.CourseSetup
import com.niranjan.ninety.data.CourseStats
import com.niranjan.ninety.domain.AttendanceSummary
import com.niranjan.ninety.domain.CourseType
import com.niranjan.ninety.domain.OpeningBalance
import com.niranjan.ninety.ui.designsystem.ActionIcon
import com.niranjan.ninety.ui.designsystem.ActionRow
import com.niranjan.ninety.ui.designsystem.LabelText
import com.niranjan.ninety.ui.designsystem.ChoiceRow
import com.niranjan.ninety.ui.designsystem.ConfirmDialog
import com.niranjan.ninety.ui.designsystem.EmptyState
import com.niranjan.ninety.ui.designsystem.NinetyAlertDialog
import com.niranjan.ninety.ui.designsystem.NinetyDatePicker
import com.niranjan.ninety.ui.designsystem.NinetyDimensions
import com.niranjan.ninety.ui.designsystem.NinetyTextField
import com.niranjan.ninety.ui.designsystem.SectionLabel
import com.niranjan.ninety.ui.displayMessage
import com.niranjan.ninety.ui.medium
import com.niranjan.ninety.ui.ninetyViewModel
import com.niranjan.ninety.ui.openingCountError
import com.niranjan.ninety.ui.percentOf
import com.niranjan.ninety.ui.setup.CourseDraft
import com.niranjan.ninety.ui.setup.CourseDraftDialog
import com.niranjan.ninety.ui.weekdayAndDate
import java.time.LocalDate
import java.util.UUID

@Composable
fun CoursesScreen(semesterId: UUID, semesterStart: LocalDate, today: LocalDate, snackbar: SnackbarHostState,
    onEditTimetable: () -> Unit, onOpenCourse: (String) -> Unit) {
    val model = ninetyViewModel<CoursesViewModel>(key = "courses-$semesterId-$today") {
        CoursesViewModel(it.repository, semesterId, today)
    }
    val stats by model.stats.collectAsStateWithLifecycle()
    val saving by model.saving.collectAsStateWithLifecycle()
    val added by model.courseAdded.collectAsStateWithLifecycle()
    var adding by rememberSaveable(semesterId) { mutableStateOf(false) }
    var showAttendanceRules by rememberSaveable { mutableStateOf(false) }
    var showStopped by rememberSaveable(semesterId) { mutableStateOf(false) }
    val addedMessage = stringResource(R.string.course_added_timetable)
    val timetableLabel = stringResource(R.string.timetable)

    CourseMessages(model, snackbar)
    LaunchedEffect(added) {
        if (added) {
            adding = false
            try {
                if (snackbar.showSnackbar(addedMessage, actionLabel = timetableLabel,
                        duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                    onEditTimetable()
                }
            } finally {
                model.courseAdded.value = false
            }
        }
    }

    val list = stats
    val active = list.orEmpty().filterNot { it.course.retired }
    if (list == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else Column {
        Column(Modifier.padding(horizontal = SpaceTokens.screenX)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.courses), Modifier.weight(1f), style = TypeTokens.title)
                ActionIcon(R.drawable.ic_info, stringResource(R.string.attendance_rules_title),
                    { showAttendanceRules = true }, modifier = Modifier.testTag("attendance_rules"), feedback = Haptic.SheetOpen)
                Spacer(Modifier.width(Metrics.gap12))
                ActionIcon(R.drawable.ic_add, stringResource(R.string.add_course), { adding = true },
                    modifier = Modifier.testTag("add_course"))
            }
        }
        val listState = tabListState()
        LazyColumn(
        Modifier.fillMaxSize().topFade(listState).testTag("courses_list"),
        state = listState,
        contentPadding = PaddingValues(start = SpaceTokens.screenX, top = Metrics.gap12, end = SpaceTokens.screenX, bottom = Metrics.gap12 + LocalIslandInset.current),
        verticalArrangement = Arrangement.spacedBy(Metrics.gap12),
    ) {
        if (active.isEmpty()) {
            item {
                EmptyState(stringResource(R.string.no_tracked_courses),
                    actionLabel = stringResource(R.string.add_course), onAction = { adding = true })
            }
        }
        itemsIndexed(active, key = { _, item -> item.course.id }) { index, item ->
            Box(Modifier.enterItem(index)) { CourseRow(item) { onOpenCourse(item.course.id) } }
        }
        item {
            ActionRow(R.drawable.ic_calendar, timetableLabel, onEditTimetable,
                modifier = Modifier.padding(top = Metrics.gap8).testTag("open_timetable"))
        }
        val stopped = list.filter { it.course.retired }
        if (stopped.isNotEmpty()) {
            item {
                val sectionState = stringResource(if (showStopped) R.string.section_expanded else R.string.section_collapsed)
                ActionRow(if (showStopped) R.drawable.ic_minus else R.drawable.ic_chevron_down,
                    stringResource(R.string.no_longer_tracked), { showStopped = !showStopped },
                    modifier = Modifier.semantics {
                        stateDescription = sectionState
                    })
            }
            if (showStopped) items(stopped, key = { it.course.id }) { item ->
                CourseRow(item) { onOpenCourse(item.course.id) }
            }
        }
        item { Spacer(Modifier.height(Metrics.gap24)) }
    }

    }
    if (showAttendanceRules) AttendanceRulesSheet { showAttendanceRules = false }
    if (adding) {
        val draft = remember { CourseDraft(loggingDate = today.toString()) }
        val names = list.orEmpty().map { CourseDraft(id = UUID.fromString(it.course.id), name = it.course.name) }
        CourseDraftDialog(draft, names, semesterStart, today,
            onSave = { input ->
                val balance = if (input.hasBalance) OpeningBalance(input.id, LocalDate.parse(input.loggingDate),
                    input.conducted.toLong(), input.present.toLong(), input.dutyLeave.toLong())
                    else null
                model.addCourse(CourseSetup(input.id, CourseInput(input.name, input.type), balance))
            },
            onDismiss = { if (!saving) adding = false },
            balanceLabel = R.string.attendance_so_far, nameTag = "course_name", saveTag = "course_save", saving = saving)
    }
}

@Composable
fun CourseDetailScreen(semesterId: UUID, courseId: String, today: LocalDate, snackbar: SnackbarHostState,
    onBack: () -> Unit, onOpenDay: (LocalDate) -> Unit) {
    val model = ninetyViewModel<CoursesViewModel>(key = "course-$semesterId-$today") {
        CoursesViewModel(it.repository, semesterId, today)
    }
    val stats by model.stats.collectAsStateWithLifecycle()
    val item = stats?.firstOrNull { it.course.id == courseId }
    CourseMessages(model, snackbar)
    var dialog by rememberSaveable(courseId) { mutableStateOf<CourseDialog?>(null) }
    val colors = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(horizontal = SpaceTokens.screenX)) {
        Row(Modifier.fillMaxWidth().padding(vertical = Metrics.gap12),
            horizontalArrangement = Arrangement.spacedBy(Metrics.gap12),
            verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(R.drawable.ic_back, stringResource(R.string.back), onBack)
            Column(Modifier.weight(1f)) {
                val name = item?.course?.name ?: stringResource(R.string.course_detail)
                Text(name, style = if (name.length > 14) TypeTokens.rowTitle else TypeTokens.title,
                    modifier = Modifier.semantics { heading() })
                if (item != null) Text(if (item.course.retired) stringResource(R.string.no_longer_tracked)
                    else typeLabel(item.course.type), style = TypeTokens.caption, color = colors.mute)
            }
            if (item != null) ActionIcon(R.drawable.ic_edit, stringResource(R.string.edit_course),
                { dialog = CourseDialog.Edit }, Modifier.testTag("course_rename"))
        }
        if (item == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (stats == null) CircularProgressIndicator()
                else EmptyState(stringResource(R.string.course_unavailable))
            }
            return@Column
        }
        val summary = item.summary
        val below = summary.standing() == CourseStanding.BELOW
        val detailState = androidx.compose.foundation.lazy.rememberLazyListState()
        LazyColumn(Modifier.fillMaxSize().topFade(detailState).testTag("course_detail"),
            state = detailState,
            contentPadding = PaddingValues(top = Metrics.gap24, bottom = Metrics.gap12 + LocalIslandInset.current),
            verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
            item {
                Column(Modifier.fillMaxWidth().padding(bottom = Metrics.gap16),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Metrics.gap16)) {
                    AttendanceRing(summary, if (below) colors.warn else colors.accent, expanded = true)
                    Text(attendanceAllowance(summary), style = TypeTokens.body,
                        color = if (below) colors.warn else colors.mute, textAlign = TextAlign.Center)
                    if (summary.conducted > 0) AttendanceDetails(summary)
                }
            }
            item {
                ActionRow(R.drawable.ic_history, stringResource(R.string.attendance_before_tracking_action),
                    { dialog = CourseDialog.Balance }, modifier = Modifier.testTag("course_balance"), showChevron = true)
            }
            item {
                if (item.course.retired) {
                    ActionRow(R.drawable.ic_add, stringResource(R.string.resume_tracking),
                        { model.resumeCourse(UUID.fromString(courseId)) },
                        supportingText = stringResource(R.string.resume_tracking_body),
                        modifier = Modifier.testTag("course_resume"))
                } else {
                    Row(Modifier.fillMaxWidth().heightIn(min = Metrics.target).testTag("course_stop")
                        .softClick(Depth.Flat, action = { dialog = CourseDialog.StopTracking }),
                        horizontalArrangement = Arrangement.spacedBy(Metrics.gap8, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_remove), null, Modifier.size(Metrics.gap18), tint = colors.danger)
                        Text(stringResource(R.string.stop_tracking_course), style = TypeTokens.label, color = colors.danger)
                    }
                }
            }
            val dates = summary.incompleteDates.sortedDescending()
            if (dates.isNotEmpty()) {
                item {
                    SectionLabel(pluralStringResource(R.plurals.course_unmarked_periods,
                        summary.missingPastPeriods.pluralQuantity(), summary.missingPastPeriods),
                        Modifier.padding(top = Metrics.gap16))
                }
                items(dates, key = { it.toEpochDay() }) { date ->
                    ActionRow(R.drawable.ic_calendar, date.weekdayAndDate(), { onOpenDay(date) },
                        showChevron = true, modifier = Modifier.testTag("course_unmarked_$date"))
                }
            }
        }
    }
    if (item == null) return
    when (dialog) {
        CourseDialog.Edit -> CourseFormDialog(item, onDismiss = { dialog = null },
            onSave = { input -> model.updateCourse(UUID.fromString(courseId), input); dialog = null })
        CourseDialog.Balance -> BalanceDialog(item, onDismiss = { dialog = null },
            onSave = { model.correctBalance(it); dialog = null })
        CourseDialog.StopTracking -> ConfirmDialog(stringResource(R.string.stop_tracking_question, item.course.name),
            stringResource(R.string.stop_tracking_body), stringResource(R.string.stop_tracking_course), destructive = true,
            onConfirm = { model.retireCourse(UUID.fromString(courseId)); dialog = null },
            onDismiss = { dialog = null })
        null -> Unit
    }
}

private enum class CourseDialog { Edit, Balance, StopTracking }

@Composable
private fun CourseMessages(model: CoursesViewModel, snackbar: SnackbarHostState) {
    val message by model.messages.collectAsStateWithLifecycle()
    val displayedMessage = message?.let { displayMessage(it) }
    LaunchedEffect(message) { displayedMessage?.let { snackbar.showSnackbar(it); model.dismissMessage() } }
}

@Composable
private fun CourseRow(item: CourseStats, onClick: () -> Unit) {
    val summary = item.summary
    val tile = LocalPalette.current.tile
    CharcoalTileContent {
        val colors = LocalPalette.current
        val below = summary.standing() == CourseStanding.BELOW
        val caption = if (summary.hasIncompleteData)
            stringResource(R.string.course_unmarked_compact, summary.missingPastPeriods)
        else attendanceAllowance(summary, compact = true)
        Row(Modifier.fillMaxWidth().testTag("course_row_${item.course.id}")
            .softClick(Depth.Flat, NinetyDimensions.panel, fill = tile,
                actionLabel = stringResource(R.string.open_course, item.course.name), action = onClick)
            .padding(horizontal = Metrics.gap16, vertical = Metrics.gap10),
            horizontalArrangement = Arrangement.spacedBy(Metrics.gap16),
            verticalAlignment = Alignment.CenterVertically) {
            AttendanceRing(summary, if (below) colors.warn else colors.accent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Metrics.gap4)) {
                Text(item.course.name, style = TypeTokens.itemTitle, color = colors.ink)
                Text(caption, style = TypeTokens.caption, color = if (below || summary.hasIncompleteData) colors.warn else colors.mute)
            }
            Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(Metrics.gap18), tint = colors.mute)
        }
    }
}

@Composable
private fun AttendanceRing(summary: AttendanceSummary, tint: Color, expanded: Boolean = false) {
    val colors = LocalPalette.current
    val total = summary.conducted
    val fraction = if (total == 0L) 0f else (summary.credited.toFloat() / total).coerceIn(0f, 1f)
    val value = percentOf(summary.credited, total)
    val label = value.replace(" ", "").replace(".0%", "%").replace(",0%", "%")
    val reduced = LocalReducedMotion.current
    val progress = animateFloatAsState(fraction, tween(Motion.slow, easing = Motion.decelerate),
        label = "Course attendance")
    val diameter = (if (expanded) SizeTokens.listRow * 2 + Metrics.gap24 else SizeTokens.listRow) * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = if (expanded) Metrics.gap6.toPx() else Metrics.focusWidth.toPx() + SpaceTokens.hairline.toPx()
            val radius = (size.minDimension - width) / 2
            drawCircle(colors.mute.copy(alpha = .16f), radius, style = Stroke(width))
            val fill = if (reduced) fraction else progress.value
            if (fill > 0f) drawArc(tint, -90f, 360f * fill, false,
                topLeft = androidx.compose.ui.geometry.Offset(width / 2, width / 2),
                size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                style = Stroke(width, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, Modifier.clearAndSetSemantics { text = androidx.compose.ui.text.AnnotatedString(value) },
                style = when {
                    expanded -> TypeTokens.display
                    label.length > 4 -> TypeTokens.caption
                    else -> TypeTokens.label
                }, maxLines = 1, color = if (total == 0L) colors.mute else colors.ink)
            if (expanded && total > 0) {
                val spoken = stringResource(R.string.counted_as_attended, summary.credited, total)
                Text(stringResource(R.string.course_credit_total, summary.credited, total),
                    Modifier.clearAndSetSemantics { contentDescription = spoken },
                    style = TypeTokens.caption, color = colors.mute)
            }
        }
    }
}

private enum class CourseStanding { BELOW, AT_LIMIT, SAFE }

private fun AttendanceSummary.standing(): CourseStanding? {
    val periodsToRecover = recovery ?: return null
    return when {
        periodsToRecover > 0 -> CourseStanding.BELOW
        safeSkips == 0L -> CourseStanding.AT_LIMIT
        else -> CourseStanding.SAFE
    }
}

@Composable
private fun attendanceAllowance(summary: AttendanceSummary, compact: Boolean = false): String {
    val recovery = summary.recovery ?: return stringResource(R.string.no_attendance_recorded)
    val skips = summary.safeSkips ?: 0L
    return when {
        recovery > 0 -> pluralStringResource(
            if (compact) R.plurals.course_recovery_compact else R.plurals.attend_next_periods,
            recovery.pluralQuantity(), recovery)
        skips > 0 -> pluralStringResource(R.plurals.can_miss_periods, skips.pluralQuantity(), skips)
        else -> stringResource(R.string.no_absences_to_spare)
    }
}

private fun Long.pluralQuantity() = coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

@Composable
private fun AttendanceDetails(summary: AttendanceSummary) {
    val colors = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = Metrics.gap12),
        horizontalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
        for ((label, count) in listOf(
            R.string.present to summary.physicallyPresent,
            R.string.duty_leave to summary.dutyLeave,
            R.string.absent to summary.conducted - summary.credited,
        )) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Metrics.gap4)) {
                Text(count.toString(), style = TypeTokens.rowTitle, color = colors.ink)
                Text(stringResource(label), style = TypeTokens.caption,
                    color = colors.mute, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun CourseFormDialog(existing: CourseStats, onDismiss: () -> Unit,
    onSave: (CourseInput) -> Unit) {
    var name by remember { mutableStateOf(existing.course.name) }
    var type by remember { mutableStateOf(runCatching { CourseType.valueOf(existing.course.type) }.getOrDefault(CourseType.THEORY)) }
    SoftSheet(stringResource(R.string.edit_course), onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Metrics.gap16)) {
            NinetyTextField(value = name, onValueChange = { name = it },
                label = { Text(stringResource(R.string.course_name)) }, singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("course_name"))
            ChoiceRow(CourseType.entries.map { it.name to typeLabel(it.name) }, type.name,
                onSelect = { type = CourseType.valueOf(it) })
            PrimaryAction(stringResource(R.string.save),
                { onSave(CourseInput(name, type, existing.course.colorArgb)) },
                Modifier.fillMaxWidth().testTag("course_save"), enabled = name.isNotBlank())
            GhostButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
}

@Composable
private fun BalanceDialog(item: CourseStats, onDismiss: () -> Unit, onSave: (OpeningBalance) -> Unit) {
    val b = item.balance
    var logging by remember { mutableStateOf(b.loggingStartDate) }
    var conducted by remember { mutableStateOf(b.conducted.toString()) }
    var present by remember { mutableStateOf(b.present.toString()) }
    var dutyLeave by remember { mutableStateOf(b.dutyLeave.toString()) }
    var pickDate by remember { mutableStateOf(false) }
    val c = conducted.toLongOrNull()
    val p = present.toLongOrNull()
    val dl = dutyLeave.toLongOrNull()
    val error = openingCountError(c, p, dl)
    com.niranjan.ninety.ui.designsystem.BackPageDialog(onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(LocalPalette.current.bg).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(SpaceTokens.screenX),
            verticalArrangement = Arrangement.spacedBy(Metrics.gap16)) {
            LabelText(stringResource(R.string.attendance_before_tracking_action), style = TypeTokens.rowTitle)
            GhostButton(onClick = { pickDate = true }) {
                Text(stringResource(R.string.tracking_starts_on, logging.medium()))
            }
            listOf(R.string.classes_held to conducted, R.string.attended_in_person to present,
                R.string.duty_leave to dutyLeave
            ).forEachIndexed { index, (label, value) ->
                NinetyTextField(value = value, singleLine = true,
                    onValueChange = { v ->
                        when (index) {
                            0 -> conducted = v
                            1 -> present = v
                            else -> dutyLeave = v
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(stringResource(label)) }, modifier = Modifier.fillMaxWidth())
            }
            if (error != null) {
                Text(stringResource(error), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            } else if (c != null && p != null && dl != null) {
                Text(stringResource(R.string.absence_count, c - p - dl), style = MaterialTheme.typography.bodySmall)
            }
            PrimaryAction(stringResource(R.string.save), {
                if (c != null && p != null && dl != null && error == null) {
                    onSave(OpeningBalance(UUID.fromString(item.course.id), logging, c, p, dl))
                }
            }, Modifier.fillMaxWidth(), enabled = error == null)
            GhostButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
    if (pickDate) {
        NinetyDatePicker(logging, onPicked = { logging = it; pickDate = false },
            onDismiss = { pickDate = false })
    }
}

private fun typeLabel(type: String): String = when (type) {
    "LAB" -> "Lab"; "OTHER" -> "Other"; else -> "Theory"
}

package com.niranjan.ninety.ui.setup

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import com.niranjan.ninety.ui.designsystem.BackMotion
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import com.niranjan.ninety.ui.designsystem.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niranjan.ninety.R
import com.niranjan.ninety.data.AppSettings
import com.niranjan.ninety.data.SemesterInfo
import com.niranjan.ninety.domain.CourseType
import com.niranjan.ninety.ui.designsystem.ActionRow
import com.niranjan.ninety.ui.designsystem.ActionIcon
import com.niranjan.ninety.ui.designsystem.LabelText
import com.niranjan.ninety.ui.designsystem.ChoiceRow
import com.niranjan.ninety.ui.designsystem.ConfirmDialog
import com.niranjan.ninety.ui.designsystem.NinetyAlertDialog
import com.niranjan.ninety.ui.designsystem.NinetyCard
import com.niranjan.ninety.ui.designsystem.NinetyDatePicker
import com.niranjan.ninety.ui.designsystem.NinetySnackbarHost
import com.niranjan.ninety.ui.designsystem.NinetyTextField
import com.niranjan.ninety.ui.designsystem.SettingSwitch
import com.niranjan.ninety.ui.designsystem.WeeklySchedule
import com.niranjan.ninety.ui.medium
import com.niranjan.ninety.ui.short
import androidx.compose.ui.semantics.contentDescription
import com.niranjan.ninety.ui.openingCountError
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(model: SetupViewModel, currentSemester: SemesterInfo? = null, settings: AppSettings = AppSettings(),
    onSaved: () -> Unit = {}, onCancel: (() -> Unit)? = null) {
    val state by model.state.collectAsStateWithLifecycle()
    val today = model.today(state.zoneId)
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.undo)
    val removedMessage = stringResource(R.string.setup_course_removed)
    val permissionMessage = stringResource(R.string.reminder_permission_denied)
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        model.setEnableReminder(granted)
        if (!granted) scope.launch { snackbar.showSnackbar(permissionMessage) }
    }
    val focus = LocalFocusManager.current
    var courseName by rememberSaveable { mutableStateOf("") }
    var courseType by rememberSaveable { mutableStateOf(CourseType.THEORY) }
    val duplicate = state.courses.any { it.name.trim().equals(courseName.trim(), ignoreCase = true) }
    val canAdd = courseName.isNotBlank() && !duplicate
    fun addCourse() {
        if (!canAdd) return
        model.addCourse(CourseDraft(name = courseName.trim(), type = courseType))
        courseName = ""
        courseType = CourseType.THEORY
    }
    var editingCourse by remember { mutableStateOf<CourseDraft?>(null) }
    var pickStart by rememberSaveable { mutableStateOf(false) }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }

    var confirmCancel by rememberSaveable { mutableStateOf(false) }
    val requestCancel: () -> Unit = {
        if (state.hasDraft) confirmCancel = true else onCancel?.invoke()
    }

    val skipWeek = state.step == 2 && state.timetable.isEmpty()
    val reduced = LocalReducedMotion.current
    val backMotion = remember { BackMotion() }
    backMotion.Handle(enabled = state.step > 0 || onCancel != null) {
        if (!state.saving) {
            if (state.step > 0) model.back() else requestCancel()
        }
    }
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }


    Scaffold(
        snackbarHost = { NinetySnackbarHost(snackbar) },
        bottomBar = {
            Surface {
                Column(Modifier.navigationBarsPadding().imePadding()) {
                    Row(Modifier.align(Alignment.CenterHorizontally).widthIn(max = Metrics.expandedWidth)
                        .fillMaxWidth().padding(horizontal = Metrics.gap24, vertical = Metrics.gap16),
                        horizontalArrangement = Arrangement.spacedBy(Metrics.gap12),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (state.step > 0) ActionIcon(R.drawable.ic_back, stringResource(R.string.setup_back),
                            { focus.clearFocus(); model.back() }, enabled = !state.saving)
                        if (state.saving) CircularProgressIndicator(Modifier.size(Metrics.gap24), strokeWidth = Metrics.focusWidth)
                        SetupAction(
                            stringResource(if (state.saving) R.string.setup_saving
                                else if (skipWeek) R.string.skip_timetable
                                else if (state.step == state.stepCount - 1) R.string.setup_start_tracking
                                else R.string.setup_continue),
                            {
                                focus.clearFocus()
                                if (state.step == 0 && state.startDate == null) model.setStartDate(today)
                                if (state.step == 1 && canAdd) addCourse()
                                if (skipWeek) model.skipEmptyTimetable()
                                else if (state.step < state.stepCount - 1) model.next()
                                else if (currentSemester == null) model.save(settings = settings)
                                else confirmFinish = true
                            },
                            icon = if (state.step == state.stepCount - 1) R.drawable.ic_check else R.drawable.ic_arrow_right,
                            enabled = !state.saving && (state.step != 1 || (!duplicate && (canAdd || state.courses.isNotEmpty()))),
                            modifier = Modifier.weight(1f).testTag("setup_action"))
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = Metrics.expandedWidth).fillMaxWidth().padding(horizontal = Metrics.gap24)) {
                if (onCancel != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        ActionIcon(R.drawable.ic_close, stringResource(R.string.cancel_setup),
                            requestCancel, enabled = !state.saving)
                    }
                } else Spacer(Modifier.height(Metrics.gap24))
                SetupProgress(state.step)
            }
            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    if (reduced) fadeIn(tween(Motion.reducedFade)) togetherWith fadeOut(tween(Motion.reducedFade))
                    else slideInHorizontally(tween(Motion.page, easing = Motion.standard)) { it * direction }
                        .togetherWith(slideOutHorizontally(tween(Motion.page, easing = Motion.standard)) { -it * direction })
                },
                modifier = Modifier.weight(1f).widthIn(max = Metrics.expandedWidth).fillMaxWidth().backLayer(backMotion),
                label = "Setup step",
            ) { step ->
                val scroll = rememberScrollState()
                LaunchedEffect(state.error) {
                    if (state.error != null && step == state.step) scroll.animateScrollTo(scroll.maxValue)
                }
                Column(Modifier.fillMaxSize().fadingScroll(scroll)
                    .padding(horizontal = Metrics.gap24).padding(top = Metrics.gap16, bottom = Metrics.gap24)) {
                    SetupIntroduction(step, isFirstSemester = currentSemester == null && onCancel == null)
                    when (step) {
                        0 -> {
                            SemesterStep(state, today, { focus.clearFocus(); pickStart = true },
                                model::setSemesterName, model::setEnterAttendanceSoFar)
                            if (onCancel == null && currentSemester == null) {
                                Spacer(Modifier.height(Metrics.gap24))
                                com.niranjan.ninety.ui.settings.SetupRestore(snackbar)
                            }
                        }
                        1 -> CoursesStep(state, today, courseName, courseType, duplicate,
                            onName = { courseName = it }, onType = { courseType = it }, onAdd = ::addCourse,
                            onEdit = { editingCourse = it }, onRemove = { id ->
                                model.removeCourse(id)?.let { removed ->
                                    scope.launch {
                                        val result = snackbar.showSnackbar(removedMessage, actionLabel = undoLabel,
                                            duration = SnackbarDuration.Short)
                                        if (result == SnackbarResult.ActionPerformed) model.restoreCourse(removed)
                                    }
                                }
                            })
                        2 -> TimetableStep(state, model::assign)
                        else -> {
                            ReviewStep(state, model::editStep)
                            if (!settings.reminderEnabled) {
                                Spacer(Modifier.height(Metrics.gap12))
                                val reminderTime = java.time.LocalTime.of(settings.reminderMinute / 60, settings.reminderMinute % 60)
                                    .format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))
                                SetupCard {
                                    SettingSwitch(stringResource(R.string.setup_reminder_at, reminderTime), state.enableReminder,
                                        enabled = !state.saving) { enabled ->
                                        if (enabled && Build.VERSION.SDK_INT >= 33 &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                                            != PackageManager.PERMISSION_GRANTED) {
                                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            model.setEnableReminder(enabled)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    state.error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = Metrics.gap16).testTag("setup_error")
                                .semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
            }
        }
    }

    editingCourse?.let { draft ->
        CourseDraftDialog(if (state.offersAttendanceSoFar(today)) state.courseForSetup(draft, today) else draft,
            state.courses, state.startDate, today,
            allowBalance = state.offersAttendanceSoFar(today),
            expandBalance = state.prefillsAttendanceSoFar(today),
            onSave = { model.updateCourse(it); editingCourse = null },
            onDismiss = { editingCourse = null })
    }
    if (confirmCancel) {
        ConfirmDialog(stringResource(R.string.discard_setup), body = null,
            stringResource(R.string.discard), onConfirm = {
                confirmCancel = false
                onCancel?.invoke()
            }, onDismiss = { confirmCancel = false })
    }
    if (confirmFinish && currentSemester != null) {
        NinetyAlertDialog(onDismissRequest = { confirmFinish = false },
            title = { LabelText(stringResource(R.string.finish_semester_question, currentSemester.entity.name)) },
            confirmButton = {
                GhostButton(onClick = {
                    confirmFinish = false
                    model.save(UUID.fromString(currentSemester.entity.id), settings)
                }, modifier = Modifier.heightIn(min = Metrics.target)) { Text(stringResource(R.string.finish_semester)) }
            },
            dismissButton = {
                GhostButton(onClick = {
                    confirmFinish = false
                    model.save(settings = settings)
                }, modifier = Modifier.heightIn(min = Metrics.target)) { Text(stringResource(R.string.keep_semester_paused)) }
            })
    }
    if (pickStart) {
        NinetyDatePicker(state.startDate ?: today,
            onPicked = { model.setStartDate(it); pickStart = false },
            onDismiss = { pickStart = false })
    }
}

@Composable
private fun SetupAction(text: String, onClick: () -> Unit, icon: Int, enabled: Boolean, modifier: Modifier) {
    val colors = LocalPalette.current
    Button(onClick = feedbackAction(Haptic.TapSoft, onClick), enabled = enabled,
        modifier = modifier.heightIn(min = Metrics.button),
        colors = ButtonDefaults.buttonColors(containerColor = lerp(colors.bg, colors.accent, .18f),
            contentColor = colors.accent)) {
        Text(text, style = TypeTokens.bodyStrong)
        Spacer(Modifier.width(Metrics.gap12))
        Icon(painterResource(icon), null, Modifier.size(Metrics.gap20))
    }
}

@Composable
private fun SetupField(label: String, hint: String, value: String, onValueChange: (String) -> Unit,
    tag: String, error: Boolean = false, onDone: () -> Unit) {
    val colors = LocalPalette.current
    var focused by remember { mutableStateOf(false) }
    val tone = when {
        error -> colors.danger
        focused -> colors.accent
        else -> colors.mute
    }
    Column {
        Text(label, style = TypeTokens.caption, color = tone)
        BasicTextField(value, onValueChange,
            modifier = Modifier.fillMaxWidth().testTag(tag).semantics { contentDescription = label }.onFocusChanged { focused = it.isFocused },
            textStyle = TypeTokens.bodyStrong.copy(color = colors.ink), singleLine = true,
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            decorationBox = { input ->
                // Keep the apparent field compact without shrinking the focus target.
                Box(Modifier.fillMaxWidth().heightIn(min = Metrics.target).padding(vertical = Metrics.gap4)
                    .background(lerp(colors.bg, tone, if (focused || error) .1f else .04f), NinetyDimensions.field)
                    .padding(horizontal = Metrics.gap14, vertical = Metrics.gap6),
                    contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, style = TypeTokens.body, color = colors.mute)
                    input()
                }
            })
    }
}

@Composable
private fun SetupCard(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(LocalPalette.current.cardSurface, NinetyDimensions.panel)
        .padding(horizontal = Metrics.gap16, vertical = Metrics.gap12),
        verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) { content() }
}

@Composable
private fun SemesterStep(state: SetupState, today: LocalDate, onPickDate: () -> Unit,
    onName: (String) -> Unit, onPastAttendance: (Boolean) -> Unit) {
    val focus = LocalFocusManager.current
    val date = state.startDate ?: today
    val colors = LocalPalette.current
    SetupCard {
        SetupField(stringResource(R.string.semester_name), stringResource(R.string.setup_semester_hint),
            state.semesterName, onName, "semester_name", error = state.error != null && state.semesterName.isBlank()) {
            focus.clearFocus()
        }
        Row(Modifier.fillMaxWidth().heightIn(min = Metrics.target).testTag("start_date")
            .clickable(role = Role.Button, onClick = feedbackAction(Haptic.SheetOpen, onPickDate)),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
            Icon(painterResource(R.drawable.ic_calendar), null, Modifier.size(Metrics.gap22), colors.accent)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.semester_start_label), style = TypeTokens.caption, color = colors.mute)
                Text(if (date == today) stringResource(R.string.setup_date_today, date.short()) else date.medium(),
                    style = TypeTokens.bodyStrong)
            }
            Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(Metrics.gap18), colors.mute)
        }
    }
    if (state.asksAboutPastAttendance(today)) {
        Spacer(Modifier.height(Metrics.gap16))
        SetupCard {
            SectionLabel(stringResource(R.string.setup_midsemester_question))
            Column(Modifier.selectableGroup()) {
                listOf(true to R.string.setup_enter_attendance, false to R.string.setup_mark_past_days).forEach { (enter, label) ->
                    val selected = state.enterAttendanceSoFar == enter
                    Row(Modifier.fillMaxWidth().heightIn(min = Metrics.target)
                        .selectable(selected, role = Role.RadioButton, onClick = feedbackAction(Haptic.Segment) { onPastAttendance(enter) }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                        SoftBadge(checked = selected)
                        Text(stringResource(label), style = TypeTokens.bodyStrong, color = if (selected) colors.accent else colors.ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun CoursesStep(state: SetupState, today: LocalDate, name: String, type: CourseType, duplicate: Boolean,
    onName: (String) -> Unit, onType: (CourseType) -> Unit, onAdd: () -> Unit,
    onEdit: (CourseDraft) -> Unit, onRemove: (UUID) -> Unit) {
    val colors = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
        SetupCard {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
                Column(Modifier.weight(1f)) {
                    SetupField(stringResource(R.string.course_name), stringResource(R.string.setup_course_hint),
                        name, onName, "draft_name", duplicate, onAdd)
                }
                ActionIcon(R.drawable.ic_add, stringResource(R.string.add_course), onAdd,
                    modifier = Modifier.padding(bottom = Metrics.focusOffset).testTag("add_course"),
                    enabled = name.isNotBlank() && !duplicate, tint = colors.accent)
            }
            if (duplicate) Text(stringResource(R.string.course_name_duplicate), style = TypeTokens.caption, color = colors.danger)
            Segments(CourseType.entries.map(::typeLabel), type.ordinal) { onType(CourseType.entries[it]) }
        }
        if (state.prefillsAttendanceSoFar(today) && state.courses.isNotEmpty()) {
            SectionLabel(stringResource(R.string.setup_add_totals))
        }
        state.courses.forEach { course ->
            val edit = stringResource(R.string.setup_edit_course, course.name)
            Row(Modifier.fillMaxWidth().softClick(Depth.R2, NinetyDimensions.panel, actionLabel = edit,
                action = { onEdit(course) }).background(LocalPalette.current.cardSurface, NinetyDimensions.panel)
                .padding(start = Metrics.gap16, end = Metrics.gap12, top = Metrics.gap12, bottom = Metrics.gap12),
                horizontalArrangement = Arrangement.spacedBy(Metrics.gap12), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(course.name, style = TypeTokens.itemTitle)
                    val details = if (state.offersAttendanceSoFar(today) && course.hasBalance)
                        "${typeLabel(course.type)} · ${course.present} / ${course.conducted}" else typeLabel(course.type)
                    Text(details, style = TypeTokens.caption, color = LocalPalette.current.mute)
                }
                Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(Metrics.gap18), LocalPalette.current.mute)
                ActionIcon(R.drawable.ic_remove, stringResource(R.string.setup_remove_course, course.name),
                    { onRemove(course.id) }, feedback = Haptic.Destructive)
            }
        }
    }
}

@Composable
private fun TimetableStep(state: SetupState, onAssign: (DayOfWeek, Int, UUID?) -> Unit) {
    WeeklySchedule(com.niranjan.ninety.domain.WeekTemplate(state.timetable.entries.groupBy(
        { it.key.first }, { it.key.second to it.value }).mapValues { it.value.toMap() }),
        state.courses.associate { it.id to it.name }, slotTag = "setup_slot", onAssign = onAssign)
}

@Composable
private fun ReviewStep(state: SetupState, onEdit: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
        ActionRow(R.drawable.ic_calendar, state.semesterName.trim(), { onEdit(0) },
            supportingText = state.startDate?.medium(), showChevron = true, enabled = !state.saving)
        ActionRow(R.drawable.ic_courses, pluralStringResource(R.plurals.course_count, state.courses.size, state.courses.size),
            { onEdit(1) }, showChevron = true, enabled = !state.saving,
            supportingText = state.courses.joinToString(limit = 3, truncated = "…") { it.name })
        val count = state.timetable.size
        ActionRow(R.drawable.ic_clock, stringResource(R.string.setup_timetable_title), { onEdit(2) },
            supportingText = if (count == 0) stringResource(R.string.setup_unscheduled)
                else pluralStringResource(R.plurals.setup_weekly_periods, count, count),
            showChevron = true, enabled = !state.saving)
    }
}

@Composable
internal fun CourseDraftDialog(existing: CourseDraft, courses: List<CourseDraft>, semesterStart: LocalDate?, today: LocalDate,
    onSave: (CourseDraft) -> Unit, onDismiss: () -> Unit,
    balanceLabel: Int = R.string.before_tracking, nameTag: String = "draft_name",
    saveTag: String = "draft_save", saving: Boolean = false,
    allowBalance: Boolean = true, expandBalance: Boolean = false) {
    val focus = LocalFocusManager.current
    var draft by remember { mutableStateOf(existing) }
    var pickLogging by remember { mutableStateOf(false) }
    var showBalance by remember { mutableStateOf(allowBalance && (expandBalance || existing.hasBalance)) }
    val nameError = when {
        draft.name.isBlank() -> R.string.course_name_required
        courses.any { it.id != draft.id && it.name.trim().lowercase(Locale.ROOT) ==
            draft.name.trim().lowercase(Locale.ROOT) } -> R.string.course_name_duplicate
        else -> null
    }
    val logging = draft.loggingDate.toLocalDateOrNull()
    val countError = if (showBalance) openingCountError(draft.conducted.toLongOrNull(),
        draft.present.toLongOrNull(), draft.dutyLeave.toLongOrNull()) else null
    val dateError = if (showBalance && (expandBalance || draft.hasBalance)) when {
        logging == null -> R.string.choose_tracking_date
        semesterStart != null && (logging < semesterStart || (draft.hasBalance && logging == semesterStart)) -> R.string.tracking_date_after_start
        logging > today -> R.string.tracking_date_by_today
        else -> null
    } else null
    NinetyAlertDialog(onDismissRequest = onDismiss,
        title = { LabelText(stringResource(if (existing.name.isBlank()) R.string.add_course else R.string.edit_course)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                NinetyTextField(value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = { Text(stringResource(R.string.course_name)) }, singleLine = true,
                    isError = nameError != null && (draft.name.isNotEmpty() || existing.name.isNotEmpty()),
                    supportingText = if (nameError != null && (draft.name.isNotEmpty() || existing.name.isNotEmpty()))
                        ({ Text(stringResource(nameError)) }) else null,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().testTag(nameTag))
                ChoiceRow(CourseType.entries.map { it.name to typeLabel(it) }, draft.type.name,
                    onSelect = { draft = draft.copy(type = CourseType.valueOf(it)) })
                if (expandBalance) {
                    Text(stringResource(R.string.attendance_so_far), style = MaterialTheme.typography.titleSmall)
                } else if (allowBalance) {
                    Row(Modifier.fillMaxWidth().heightIn(min = Metrics.target)
                        .toggleable(value = showBalance, role = Role.Checkbox, onValueChange = toggleFeedback { showBalance = it }),
                        verticalAlignment = Alignment.CenterVertically) {
                        SoftBadge(checked = showBalance)
                        Spacer(Modifier.width(Metrics.gap12))
                        Text(stringResource(balanceLabel),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (showBalance) {
                    GhostButton(onClick = { pickLogging = true }, modifier = Modifier.heightIn(min = Metrics.target)) {
                        Text(stringResource(R.string.tracking_starts_on,
                            logging?.medium() ?: stringResource(R.string.choose_date)))
                    }
                    dateError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                    val fields = listOf(
                        Triple(R.string.classes_held, draft.conducted, { value: String -> draft = draft.copy(conducted = value) }),
                        Triple(R.string.attended_in_person, draft.present, { value: String -> draft = draft.copy(present = value) }),
                        Triple(R.string.duty_leave, draft.dutyLeave, { value: String -> draft = draft.copy(dutyLeave = value) }),
                    )
                    fields.forEach { (label, value, onChange) ->
                        NinetyTextField(value = value, onValueChange = onChange,
                            label = { Text(stringResource(label)) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = value.toLongOrNull()?.let { it < 0 } ?: true,
                            modifier = Modifier.fillMaxWidth())
                    }
                    if (countError != null) {
                        Text(stringResource(countError), color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    } else {
                        val absent = draft.conducted.toLong() - draft.present.toLong() -
                            draft.dutyLeave.toLong()
                        Text(stringResource(R.string.absence_count, absent), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            GhostButton(onClick = {
                if (!allowBalance) onSave(existing.copy(name = draft.name, type = draft.type))
                else onSave(if (showBalance) draft else draft.copy(conducted = "0",
                    present = "0", dutyLeave = "0"))
            }, enabled = !saving && nameError == null && countError == null && dateError == null,
                modifier = Modifier.heightIn(min = Metrics.target).testTag(saveTag)) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { GhostButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
    if (pickLogging) {
        NinetyDatePicker(logging ?: semesterStart ?: today,
            onPicked = { draft = draft.copy(loggingDate = it.toString()); pickLogging = false },
            onDismiss = { pickLogging = false }, minDate = semesterStart, maxDate = today)
    }
}

private fun String.toLocalDateOrNull(): LocalDate? =
    runCatching { LocalDate.parse(this) }.getOrNull()

private fun typeLabel(type: CourseType): String = when (type) {
    CourseType.LAB -> "Lab"; CourseType.OTHER -> "Other"; else -> "Theory"
}

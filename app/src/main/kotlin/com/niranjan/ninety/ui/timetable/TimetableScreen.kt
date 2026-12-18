package com.niranjan.ninety.ui.timetable

import com.niranjan.ninety.ui.designsystem.LocalIslandInset
import com.niranjan.ninety.ui.designsystem.fadingScroll
import com.niranjan.ninety.ui.designsystem.Metrics
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.niranjan.ninety.ui.designsystem.GhostButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niranjan.ninety.R
import com.niranjan.ninety.data.ConflictInfo
import com.niranjan.ninety.data.CourseEntity
import com.niranjan.ninety.data.CourseInput
import com.niranjan.ninety.data.CourseSetup
import com.niranjan.ninety.ui.setup.CourseDraft
import com.niranjan.ninety.ui.setup.CourseDraftDialog
import com.niranjan.ninety.domain.WeekTemplate
import com.niranjan.ninety.ui.designsystem.ActionRow
import com.niranjan.ninety.ui.designsystem.LabelText
import com.niranjan.ninety.ui.designsystem.NinetyAlertDialog
import com.niranjan.ninety.ui.designsystem.NinetyDatePicker
import com.niranjan.ninety.ui.designsystem.SectionLabel
import com.niranjan.ninety.ui.designsystem.WeeklySchedule
import com.niranjan.ninety.ui.displayMessage
import com.niranjan.ninety.ui.ninetyViewModel
import com.niranjan.ninety.ui.weekdayAndDate
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

internal typealias TimetableExitHandler = (() -> Unit) -> Unit

@Composable
internal fun TimetableScreen(semesterId: UUID, semesterStart: LocalDate, today: LocalDate, snackbar: SnackbarHostState, modifier: Modifier,
    registerExitHandler: (TimetableExitHandler?) -> Unit) {
    val model = ninetyViewModel<TimetableViewModel>(key = "timetable-$semesterId") {
        TimetableViewModel(it.repository, semesterId)
    }
    val versions by model.versions.collectAsStateWithLifecycle()
    val courses by model.courses.collectAsStateWithLifecycle()
    val draft by model.draft.collectAsStateWithLifecycle()
    val effectiveFrom by model.effectiveFrom.collectAsStateWithLifecycle()
    val message by model.messages.collectAsStateWithLifecycle()
    val displayedMessage = message?.let { displayMessage(it) }
    val saving by model.saving.collectAsStateWithLifecycle()
    val addingCourse by model.addingCourse.collectAsStateWithLifecycle()
    val preview by model.preview.collectAsStateWithLifecycle()
    var conflicts by remember { mutableStateOf<List<ConflictInfo>?>(null) }
    var pickEffective by remember { mutableStateOf(false) }
    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun showSaveResult(result: List<ConflictInfo>) {
        if (result.isNotEmpty()) conflicts = result
    }

    fun requestExit(leave: () -> Unit) {
        if (model.saving.value) return
        if (model.hasChanges()) {
            pendingExit = leave
        } else {
            model.cancelEditing()
            leave()
        }
    }
    DisposableEffect(model, draft != null) {
        registerExitHandler(if (draft != null) ::requestExit else null)
        onDispose { registerExitHandler(null) }
    }


    pendingExit?.let { leave ->
        NinetyAlertDialog(onDismissRequest = { pendingExit = null },
            title = { LabelText(stringResource(R.string.discard_timetable)) },
            confirmButton = {
                GhostButton(onClick = {
                    pendingExit = null
                    model.cancelEditing()
                    leave()
                }) { Text(stringResource(R.string.discard)) }
            },
            dismissButton = {
                GhostButton(onClick = { pendingExit = null }) { Text(stringResource(R.string.keep_editing)) }
            })
    }

    val weekday = today.dayOfWeek.takeIf { it.value <= DayOfWeek.FRIDAY.value } ?: DayOfWeek.MONDAY

    LaunchedEffect(message) { displayedMessage?.let { snackbar.showSnackbar(it); model.dismissMessage() } }

    val savedVersions = versions
    val firstTimetable = savedVersions?.isEmpty() == true
    val template = draft ?: savedVersions?.lastOrNull()?.template
    val inset = LocalIslandInset.current
    Column(modifier.fillMaxSize().padding(horizontal = Metrics.gap24)
        .padding(bottom = if (draft != null) inset else Metrics.zero)) {
        Column(Modifier.weight(1f).fillMaxWidth().fadingScroll(rememberScrollState())) {
            if (draft == null && savedVersions != null) {
                ActionRow(R.drawable.ic_edit, stringResource(R.string.edit_timetable),
                    { model.startEditing(savedVersions.lastOrNull()?.template, if (firstTimetable) semesterStart else today) },
                    modifier = Modifier.testTag("timetable_edit"))
            } else if (draft != null) {
                ActionRow(R.drawable.ic_calendar, stringResource(R.string.timetable_effective_label),
                    onClick = { pickEffective = true }, enabled = !saving && !firstTimetable, showChevron = !firstTimetable,
                    modifier = Modifier.testTag("timetable_effective_date"),
                    supportingText = effectiveFrom.weekdayAndDate())
                if (!firstTimetable && effectiveFrom < today) Text(stringResource(R.string.effective_date_past),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = Metrics.gap8))
            }
            Spacer(Modifier.height(Metrics.gap16))
            when {
                template != null -> TimetableGrid(template, courses, weekday,
                    editable = draft != null && !saving, onAssign = model::edit)
                savedVersions == null -> CircularProgressIndicator()
                else -> Text(stringResource(R.string.no_timetable),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (draft != null) {
                Spacer(Modifier.height(Metrics.gap12))
                ActionRow(R.drawable.ic_add, stringResource(R.string.add_course),
                    onClick = { model.addingCourse.value = true }, enabled = !saving,
                    modifier = Modifier.testTag("add_course"))
            }
            if (draft == null && savedVersions != null && savedVersions.size > 1) {
                Spacer(Modifier.height(Metrics.gap16))
                SectionLabel(stringResource(R.string.earlier_versions))
                savedVersions.dropLast(1).asReversed().forEach { version ->
                    Text(stringResource(R.string.effective_from, version.effectiveFrom.weekdayAndDate()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Metrics.gap4))
                }
            }
            Spacer(Modifier.height(Metrics.gap16 + if (draft == null) inset else Metrics.zero))
        }
        if (draft != null) {
            Row(Modifier.fillMaxWidth().padding(top = Metrics.gap12),
                horizontalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                GhostButton(onClick = { requestExit {} }, enabled = !saving,
                    modifier = Modifier.weight(1f).testTag("timetable_cancel")) {
                    Text(stringResource(R.string.cancel))
                }
                Button(onClick = { model.save(today, ::showSaveResult) },
                    enabled = !saving && if (firstTimetable) draft?.isEmpty() == false else effectiveFrom >= today,
                    modifier = Modifier.weight(1f).heightIn(min = com.niranjan.ninety.ui.designsystem.SizeTokens.pillButton)
                        .testTag("timetable_save")) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }

    if (draft != null && addingCourse) {
        val course = remember { CourseDraft() }
        val names = courses.map { CourseDraft(id = UUID.fromString(it.id), name = it.name) }
        CourseDraftDialog(course, names,
            onSave = { model.addCourse(CourseSetup(it.id, CourseInput(it.name, it.type))) },
            onDismiss = { if (!saving) model.addingCourse.value = false },
            nameTag = "course_name", saveTag = "course_save", saving = saving)
    }

    preview?.let { list ->
        TimetableConflictDialog(list, preview = true,
            onConfirm = { model.confirmSave(::showSaveResult) }, onDismiss = model::cancelPreview)
    }

    conflicts?.let { list ->
        val close = { conflicts = null }
        TimetableConflictDialog(list, preview = false, onConfirm = close, onDismiss = close)
    }

    if (pickEffective) {
        NinetyDatePicker(effectiveFrom, onPicked = { model.setEffective(it); pickEffective = false },
            onDismiss = { pickEffective = false }, minDate = today)
    }
}

@Composable
private fun TimetableConflictDialog(conflicts: List<ConflictInfo>, preview: Boolean,
    onConfirm: () -> Unit, onDismiss: () -> Unit) {
    NinetyAlertDialog(onDismissRequest = onDismiss,
        title = { LabelText(stringResource(if (preview) R.string.timetable_preview_title else R.string.timetable_saved)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
                Text(pluralStringResource(
                    if (preview) R.plurals.timetable_preview_conflicts else R.plurals.timetable_saved_conflicts,
                    conflicts.size, conflicts.size))
                conflicts.forEach { conflict ->
                    val period = conflict.slot?.let { stringResource(R.string.numbered_period, it) }
                        ?: stringResource(R.string.extra_class)
                    Text(stringResource(R.string.timetable_conflict_period,
                        conflict.date.weekdayAndDate(), period, conflict.courseName))
                }
            }
        },
        confirmButton = {
            GhostButton(onClick = onConfirm, modifier = Modifier.heightIn(min = Metrics.target)) {
                Text(stringResource(if (preview) R.string.save_anyway else R.string.done))
            }
        },
        dismissButton = if (preview) ({
            GhostButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Metrics.target)) {
                Text(stringResource(R.string.cancel))
            }
        }) else null)
}

@Composable
private fun TimetableGrid(template: WeekTemplate, courses: List<CourseEntity>, initialWeekday: DayOfWeek,
    editable: Boolean,
    onAssign: (DayOfWeek, Int, UUID?) -> Unit) {
    WeeklySchedule(template, courses.filter { !it.retired }.associate { UUID.fromString(it.id) to it.name },
        editable = editable, initialWeekday = initialWeekday, onAssign = onAssign)
}

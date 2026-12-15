package com.niranjan.ninety.ui.settings

import com.niranjan.ninety.ui.designsystem.LocalIslandInset
import com.niranjan.ninety.ui.designsystem.fadingScroll
import com.niranjan.ninety.ui.designsystem.Metrics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Alignment
import com.niranjan.ninety.ui.designsystem.BackPageDialog
import androidx.compose.ui.window.DialogProperties
import com.niranjan.ninety.ui.designsystem.ActionIcon
import com.niranjan.ninety.ui.designsystem.LocalPalette
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import com.niranjan.ninety.ui.designsystem.GhostButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niranjan.ninety.R
import com.niranjan.ninety.data.SemesterInfo
import com.niranjan.ninety.ui.designsystem.ActionRow
import com.niranjan.ninety.ui.designsystem.LabelText
import com.niranjan.ninety.ui.designsystem.ConfirmDialog
import com.niranjan.ninety.ui.designsystem.EmptyState
import com.niranjan.ninety.ui.designsystem.NinetyDatePicker
import com.niranjan.ninety.ui.designsystem.NinetyTextField
import com.niranjan.ninety.ui.displayMessage
import com.niranjan.ninety.ui.medium
import com.niranjan.ninety.ui.ninetyViewModel
import java.time.LocalDate
import java.util.UUID

@Composable
fun SemesterScreen(id: UUID, snackbar: SnackbarHostState, onViewSemester: () -> Unit, onActiveChanged: () -> Unit, onDeleted: () -> Unit) {
    val model = ninetyViewModel<SettingsViewModel> { SettingsViewModel(it) }
    val state by model.appState.collectAsStateWithLifecycle()
    val message by model.messages.collectAsStateWithLifecycle()
    val editError by model.semesterEditError.collectAsStateWithLifecycle()
    val saving by model.savingSemester.collectAsStateWithLifecycle()
    val displayedMessage = message?.let { displayMessage(it) }
    LaunchedEffect(message) { displayedMessage?.let { snackbar.showSnackbar(it); model.dismissMessages() } }
    val semester = state.semesters.firstOrNull { it.entity.id == id.toString() }
    if (semester == null) {
        if (state.loaded) EmptyState(stringResource(R.string.semester_unavailable))
        return
    }
    val archived = semester.entity.archived
    val current = state.activeSemesterId == id
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().fadingScroll(rememberScrollState()).padding(bottom = LocalIslandInset.current)
            .padding(horizontal = Metrics.gap24, vertical = Metrics.gap16),
        verticalArrangement = Arrangement.spacedBy(Metrics.gap12),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Metrics.gap4)) {
            Text(semester.entity.name, style = MaterialTheme.typography.headlineSmall)
            Text(semesterSummary(semester, current), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ActionRow(R.drawable.ic_calendar, stringResource(R.string.view_records), onViewSemester,
            modifier = Modifier.testTag("browse_$id"), showChevron = true)
        ActionRow(R.drawable.ic_edit, stringResource(R.string.edit_semester), {
            model.clearSemesterEditError()
            editing = true
        })
        if (!current && !archived) {
            ActionRow(R.drawable.ic_check, stringResource(R.string.make_current), {
                model.activateSemester(semester, onActiveChanged)
            })
        }
        if (current) {
            ActionRow(R.drawable.ic_check, stringResource(R.string.finish_semester),
                onClick = { confirmFinish = true }, modifier = Modifier.testTag("semester_lifecycle_$id"))
        }
        GhostButton(onClick = { confirmDelete = true }, enabled = !saving,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = Metrics.gap8)
                .testTag("delete_semester")) {
            Text(stringResource(R.string.delete_semester), color = MaterialTheme.colorScheme.error)
        }
    }
    if (editing) {
        val closeEditor = { if (!saving) editing = false }
        BackPageDialog(onDismissRequest = closeEditor,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            EditSemester(semester.entity.name, semester.semester.startDate,
                saving, editError?.let { displayMessage(it) }, onEdit = model::clearSemesterEditError,
                onSave = { name, date -> model.updateSemester(semester, name, date) { editing = false } },
                onDismiss = closeEditor)
        }
    }
    if (confirmDelete) {
        ConfirmDialog(stringResource(R.string.delete_semester_question, semester.entity.name),
            stringResource(R.string.delete_semester_body), stringResource(R.string.delete_semester),
            destructive = true,
            onConfirm = { confirmDelete = false; model.deleteSemester(id, onDeleted) },
            onDismiss = { confirmDelete = false })
    }
    if (confirmFinish) {
        ConfirmDialog(stringResource(R.string.finish_semester_question, semester.entity.name),
            stringResource(R.string.finish_semester_body), stringResource(R.string.finish_semester),
            onConfirm = { model.finishSemester(id); confirmFinish = false },
            onDismiss = { confirmFinish = false })
    }
}

@Composable
internal fun semesterSummary(semester: SemesterInfo, current: Boolean): String {
    val started = stringResource(R.string.semester_started, semester.semester.startDate.medium())
    val finished = semester.entity.completedDay?.let(LocalDate::ofEpochDay)
    return when {
        semester.entity.archived && finished != null ->
            stringResource(R.string.semester_started_finished_on, started, finished.medium())
        semester.entity.archived -> stringResource(R.string.semester_name_finished, started)
        current -> stringResource(R.string.semester_current_started, started)
        else -> stringResource(R.string.semester_paused_summary, started)
    }
}

@Composable
private fun EditSemester(originalName: String, originalDate: LocalDate,
    saving: Boolean, error: String?, onEdit: () -> Unit, onSave: (String, LocalDate) -> Unit,
    onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(originalName) }
    var startDay by rememberSaveable { mutableLongStateOf(originalDate.toEpochDay()) }
    var pickStart by rememberSaveable { mutableStateOf(false) }

    val date = LocalDate.ofEpochDay(startDay)
    Column(Modifier.fillMaxSize().background(LocalPalette.current.bg).safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(Metrics.gap24),
        verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Metrics.gap12),
            verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(R.drawable.ic_back, stringResource(R.string.back), onDismiss, enabled = !saving)
            Text(stringResource(R.string.edit_semester_heading), style = MaterialTheme.typography.headlineSmall)
        }
        NinetyTextField(name, { name = it; onEdit() }, modifier = Modifier.fillMaxWidth(), enabled = !saving,
            label = { Text(stringResource(R.string.semester_name)) }, singleLine = true)
        ActionRow(R.drawable.ic_calendar, stringResource(R.string.semester_start_label),
            { pickStart = true }, showChevron = true, enabled = !saving,
            supportingText = date.medium())
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
            GhostButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = Metrics.target)) {
                Text(stringResource(R.string.cancel))
            }
            GhostButton(onClick = { onSave(name, date) }, enabled = !saving && name.isNotBlank(),
                modifier = Modifier.heightIn(min = Metrics.target)) { LabelText(stringResource(R.string.save)) }
        }
    }
    if (pickStart) NinetyDatePicker(date, onPicked = { startDay = it.toEpochDay(); pickStart = false; onEdit() },
        onDismiss = { pickStart = false })
}

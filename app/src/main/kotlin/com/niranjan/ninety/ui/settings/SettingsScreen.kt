package com.niranjan.ninety.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.draw.clipToBounds
import com.niranjan.ninety.ui.designsystem.LocalIslandInset
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.*
import com.niranjan.ninety.ui.designsystem.*
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niranjan.ninety.R
import com.niranjan.ninety.data.BackupCodec
import com.niranjan.ninety.data.BackupException
import com.niranjan.ninety.BuildConfig
import androidx.compose.ui.platform.LocalUriHandler
import com.niranjan.ninety.ui.designsystem.ActionRow
import com.niranjan.ninety.ui.designsystem.LabelText
import com.niranjan.ninety.ui.designsystem.NinetyAlertDialog
import com.niranjan.ninety.ui.designsystem.LocalHaptics
import com.niranjan.ninety.ui.designsystem.Haptic
import com.niranjan.ninety.ui.designsystem.NinetyDimensions
import com.niranjan.ninety.ui.designsystem.SectionLabel
import com.niranjan.ninety.ui.designsystem.SettingSwitch
import com.niranjan.ninety.ui.displayMessage
import com.niranjan.ninety.ui.guard
import com.niranjan.ninety.ui.ninetyViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(snackbar: SnackbarHostState, updates: com.niranjan.ninety.ui.Updates, onNewSemester: () -> Unit = {},
    onOpenSemester: (UUID) -> Unit) {
    val model = ninetyViewModel<SettingsViewModel>(key = "settings") { SettingsViewModel(it) }
    val state by model.appState.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    val message by model.messages.collectAsStateWithLifecycle()
    val displayedMessage = message?.let { displayMessage(it) }
    val info by model.info.collectAsStateWithLifecycle()
    val busy by model.busy.collectAsStateWithLifecycle()
    val lastBackup by model.lastBackup.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    var exporting by rememberSaveable { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    var license by remember { mutableStateOf(false) }

    val backupSaved = stringResource(R.string.backup_saved)
    val backupWriteFailed = stringResource(R.string.backup_write_failed)
    val locale = LocalLocale.current.platformLocale
    val timestampFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale).withZone(ZoneId.systemDefault())
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            exporting = true
            model.exportBackup(onWritten = { model.info.value = backupSaved }) { bytes ->
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw BackupException(backupWriteFailed)
                stream.use { it.write(bytes) }
            }
        }
    }
    val openBackup = restorePicker(model) { exporting = false }
    val permissionMessage = stringResource(R.string.reminder_permission_denied)
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) model.setReminder(true)
        else model.messages.value = permissionMessage
    }

    LaunchedEffect(message, info) {
        displayedMessage?.let { snackbar.showSnackbar(it); model.dismissMessages() }
        info?.let { snackbar.showSnackbar(it); model.dismissMessages() }
    }

    Column(Modifier.fillMaxSize().fadingScroll(tabScrollState()).padding(bottom = LocalIslandInset.current).padding(horizontal = SpaceTokens.screenX),
        verticalArrangement = Arrangement.spacedBy(Metrics.gap16)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.semesters), Modifier.weight(1f))
            ActionIcon(R.drawable.ic_add, stringResource(R.string.new_semester), onNewSemester,
                Modifier.testTag("new_semester"))
        }
        NinetyCard(Modifier.fillMaxWidth()) {
        state.semesters.forEachIndexed { index, semester ->
            if (index > 0) HorizontalDivider(color = LocalPalette.current.shadowDark)
            val id = UUID.fromString(semester.entity.id)
            Row(Modifier.fillMaxWidth().heightIn(min = SizeTokens.listRow).testTag("open_semester_$id")
                .clickable { haptics.play(Haptic.TapSoft); onOpenSemester(id) }.padding(horizontal = Metrics.gap18),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                Box(Modifier.size(SizeTokens.dot).background(if (id == state.activeSemesterId)
                    LocalPalette.current.accent else LocalPalette.current.shadowDark, CircleShape))
                Column(Modifier.weight(1f)) {
                    Text(semester.entity.name, style = TypeTokens.bodyStrong)
                    Text(semesterSummary(semester, id == state.activeSemesterId), style = TypeTokens.caption,
                        color = LocalPalette.current.mute)
                }
                Icon(painterResource(R.drawable.ic_forward), null, Modifier.size(Metrics.gap18))
            }
        }
        }
        val options = listOf("SYSTEM" to R.string.theme_system, "LIGHT" to R.string.theme_light, "DARK" to R.string.theme_dark)
        val themeLabel = stringResource(R.string.theme)
        Segments(options.map { stringResource(it.second) }, options.indexOfFirst { it.first == state.settings.theme }.coerceAtLeast(0),
            modifier = Modifier.semantics { paneTitle = themeLabel }) {
            model.setTheme(options[it].first)
        }
        Column(Modifier.neumorphic(Depth.R3).padding(horizontal = Metrics.gap18)) {
            SettingSwitch(stringResource(R.string.haptic_feedback), state.settings.haptics, onChange = model::setHaptics)
            HorizontalDivider(color = LocalPalette.current.shadowDark)
            SettingSwitch(stringResource(R.string.daily_reminder), state.settings.reminderEnabled, accessory = {
                if (state.settings.reminderEnabled) {
                    val reminderTime = java.time.LocalTime.of(state.settings.reminderMinute / 60,
                        state.settings.reminderMinute % 60).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                    val description = stringResource(R.string.reminder_time)
                    Box(Modifier.padding(end = Metrics.gap12).heightIn(min = SizeTokens.touchMin)
                        .semantics { contentDescription = description }
                        .softClick(Depth.I2, feedback = Haptic.SheetOpen) { pickTime = true }
                        .padding(horizontal = Metrics.gap12), contentAlignment = Alignment.Center) {
                        Text(reminderTime, style = TypeTokens.label)
                    }
                }
            }) { on ->
                if (on && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    model.setReminder(on)
                }
            }
        }

        if (state.settings.reminderEnabled) ReminderAccessRow()
        val backupLabel = stringResource(R.string.backup)
        val restoreLabel = stringResource(R.string.restore_backup)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics { paneTitle = backupLabel }, horizontalArrangement = Arrangement.spacedBy(Metrics.gap14)) {
            GhostButton({ exportLauncher.launch("ninety-backup-${LocalDate.now()}.json") },
                Modifier.weight(1f).fillMaxHeight().testTag("export_backup"), !busy, loading = busy && exporting) {
                Icon(painterResource(R.drawable.ic_upload), null, Modifier.size(Metrics.gap20))
                Spacer(Modifier.width(Metrics.gap8))
                Text(stringResource(R.string.save_backup))
            }
            GhostButton(openBackup,
                Modifier.weight(1f).fillMaxHeight().testTag("import_backup").semantics { contentDescription = restoreLabel }, !busy, loading = busy && !exporting) {
                Icon(painterResource(R.drawable.ic_download), null, Modifier.size(Metrics.gap20))
                Spacer(Modifier.width(Metrics.gap8))
                Text("Restore")
            }
        }
        lastBackup?.let {
            val backupTime = timestampFormat.format(it)
            Text(stringResource(R.string.last_backup, backupTime),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = NinetyDimensions.small).testTag("last_backup"))
            if (model.isBackupOverdue(lastBackup)) {
                Text(stringResource(R.string.backup_reminder_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = NinetyDimensions.small, vertical = Metrics.gap4))
            }
        }

        UpdateSettings(updates)

        ActionRow(R.drawable.ic_info, stringResource(R.string.about_ninety), { about = true },
            showChevron = true, modifier = Modifier.testTag("open_about"))
        Spacer(Modifier.height(Metrics.gap24))
    }

    if (about) BackPageDialog(onDismissRequest = { about = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        val colors = LocalPalette.current
        val uriHandler = LocalUriHandler.current
        var expanded by rememberSaveable { mutableStateOf(false) }
        val browserError = stringResource(R.string.browser_error)
        fun openLink(url: String) {
            try {
                uriHandler.openUri(url)
            } catch (_: IllegalArgumentException) {
                android.widget.Toast.makeText(context, browserError, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        Column(Modifier.fillMaxSize().background(colors.bg).safeDrawingPadding()) {
            Row(Modifier.padding(horizontal = SpaceTokens.screenX, vertical = Metrics.gap12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpaceTokens.itemGap)) {
                ActionIcon(R.drawable.ic_back, stringResource(R.string.back), { about = false })
                Text(stringResource(R.string.about_ninety), style = TypeTokens.title)
            }
            Column(Modifier.fillMaxWidth().fadingScroll(rememberScrollState()).padding(SpaceTokens.screenX),
                verticalArrangement = Arrangement.spacedBy(Metrics.gap16)) {
                Row(Modifier.fillMaxWidth().background(colors.cardSurface, NinetyDimensions.panel)
                    .padding(Metrics.gap16), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Metrics.gap16)) {
                    Icon(painterResource(R.drawable.ic_ninety), null, Modifier.size(SizeTokens.navItem), colors.accent)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Metrics.gap4)) {
                        Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = TypeTokens.rowTitle)
                        Text(stringResource(R.string.about_privacy), style = TypeTokens.body, color = colors.mute)
                    }
                }
                Column(Modifier.fillMaxWidth().background(colors.cardSurface, NinetyDimensions.panel)) {
                    val description = stringResource(if (expanded) R.string.section_expanded else R.string.section_collapsed)
                    Row(Modifier.fillMaxWidth().testTag("about_rules").semantics { stateDescription = description }
                        .clickable(role = androidx.compose.ui.semantics.Role.Button,
                            onClick = feedbackAction(Haptic.TapSoft) { expanded = !expanded })
                        .padding(Metrics.gap16), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                        Text(stringResource(R.string.attendance_rules_title), Modifier.weight(1f), style = TypeTokens.bodyStrong)
                        Icon(painterResource(if (expanded) R.drawable.ic_minus else R.drawable.ic_chevron_down),
                            null, Modifier.size(Metrics.gap20), colors.mute)
                    }
                    val duration = if (LocalReducedMotion.current) 0 else Motion.base
                    AnimatedVisibility(
                        visible = expanded,
                        modifier = Modifier.fillMaxWidth().clipToBounds(),
                        enter = expandVertically(tween(duration), expandFrom = Alignment.Top) +
                            slideInVertically(tween(duration)) { -it / 8 },
                        exit = shrinkVertically(tween(duration), shrinkTowards = Alignment.Top) +
                            slideOutVertically(tween(duration)) { -it / 8 },
                    ) {
                        Column(Modifier.padding(start = Metrics.gap16, end = Metrics.gap16, bottom = Metrics.gap16),
                            verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                            for (paragraph in listOf(R.string.attendance_rules_credit, R.string.attendance_rules_exclusions,
                                R.string.attendance_rules_allowance)) {
                                Text(stringResource(paragraph), style = TypeTokens.body, color = colors.mute)
                            }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = Metrics.gap8),
                    verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                    SectionLabel(stringResource(R.string.about_creator))
                    ActionRow(R.drawable.ic_ninety, "Niranjan V S", { openLink("https://github.com/vsniranjan") },
                        modifier = Modifier.testTag("creator_profile"), supportingText = "GitHub · @vsniranjan", showChevron = true)
                    ActionRow(R.drawable.ic_courses, stringResource(R.string.about_source),
                        { openLink("https://github.com/vsniranjan/ninety") }, showChevron = true)
                    ActionRow(R.drawable.ic_info, stringResource(R.string.font_license), { license = true }, showChevron = true)
                }
                if (BuildConfig.DEBUG) {
                    ActionRow(R.drawable.ic_info, "Component gallery", {
                        context.startActivity(android.content.Intent().setClassName(context, "com.niranjan.ninety.GalleryActivity")
                            .putExtra("haptics", state.settings.haptics))
                    })
                }
            }
        }
    }
    if (license) {
        val notice = remember(resources) { resources.openRawResource(R.raw.nunito_license).bufferedReader().use { it.readText() } }
        NinetyAlertDialog(onDismissRequest = { license = false }, title = { LabelText("Nunito · SIL OFL 1.1") },
            text = { Text(notice, modifier = Modifier.heightIn(max = Metrics.licenseMax).verticalScroll(rememberScrollState()),
                style = MaterialTheme.typography.bodySmall) },
            confirmButton = { GhostButton(onClick = { license = false }) { Text(stringResource(R.string.done)) } })
    }

    if (pickTime) TimeWheel(stringResource(R.string.reminder_time), state.settings.reminderMinute,
        { pickTime = false }) { model.setReminderTime(it); pickTime = false }
}

@Composable
internal fun SetupRestore(snackbar: SnackbarHostState) {
    val model = ninetyViewModel<SettingsViewModel>(key = "setup-restore") { SettingsViewModel(it) }
    val busy by model.busy.collectAsStateWithLifecycle()
    val message by model.messages.collectAsStateWithLifecycle()
    val error = message?.let { displayMessage(it) }
    LaunchedEffect(error) {
        if (error != null) {
            snackbar.showSnackbar(error)
            model.dismissMessages()
        }
    }
    val openBackup = restorePicker(model) {}
    Row(Modifier.fillMaxWidth().heightIn(min = Metrics.target).testTag("setup_restore")
        .clickable(enabled = !busy, role = androidx.compose.ui.semantics.Role.Button, onClick = openBackup),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(Metrics.gap18))
        else Icon(painterResource(R.drawable.ic_download), null, Modifier.size(Metrics.gap18), LocalPalette.current.mute)
        Spacer(Modifier.width(Metrics.gap8))
        Text(stringResource(R.string.restore_backup), style = TypeTokens.label, color = LocalPalette.current.mute)
    }
    Spacer(Modifier.height(Metrics.gap16))
}

@Composable
private fun restorePicker(model: SettingsViewModel, onSelected: () -> Unit): () -> Unit {
    val pendingRestore by model.pendingRestore.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val backupReadFailed = stringResource(R.string.backup_read_failed)
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { chosen ->
            onSelected()
            scope.launch {
                model.messages.guard {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(chosen)?.use(BackupCodec::read)
                            ?: throw BackupException(backupReadFailed)
                    }
                    model.previewRestore(bytes)
                }
            }
        }
    }
    pendingRestore?.let { (_, preview) ->
        NinetyAlertDialog(onDismissRequest = model::cancelRestore,
            title = { LabelText(stringResource(R.string.restore_question)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
                    val timestamp = preview.createdAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
                    val date = if (timestamp == null) stringResource(R.string.backup_date_unknown) else {
                        val localDate = timestamp.atZone(ZoneId.systemDefault()).toLocalDate()
                        val dateText = localDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))
                        val timeText = DateFormat.getTimeFormat(context).format(Date.from(timestamp))
                        stringResource(R.string.backup_from, stringResource(R.string.backup_date_time, dateText, timeText))
                    }
                    Text(date)
                    Text(stringResource(R.string.backup_counts,
                        pluralStringResource(R.plurals.semester_count, preview.semesters, preview.semesters),
                        pluralStringResource(R.plurals.course_count, preview.courses, preview.courses),
                        pluralStringResource(R.plurals.period_count, preview.sessions, preview.sessions),
                        pluralStringResource(R.plurals.marked_period_count, preview.outcomes, preview.outcomes)))
                    Text(stringResource(R.string.replace_backup_warning))
                }
            },
            confirmButton = {
                GhostButton(onClick = model::confirmRestore, feedback = Haptic.Destructive,
                    modifier = Modifier.testTag("restore_confirm")) {
                    Text(stringResource(R.string.replace_my_data), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { GhostButton(onClick = model::cancelRestore) { Text(stringResource(R.string.cancel)) } })
    }

    return { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
}

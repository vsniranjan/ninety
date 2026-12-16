package com.niranjan.ninety.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niranjan.ninety.R
import com.niranjan.ninety.platform.ReminderNotifier
import com.niranjan.ninety.platform.ReminderScheduler
import com.niranjan.ninety.platform.canScheduleRemindersExactly
import com.niranjan.ninety.ui.designsystem.*

private enum class MissingAccess { Notifications, Channel, Exact }

private fun Context.missingAccess(): MissingAccess? {
    val manager = getSystemService(NotificationManager::class.java)
    return when {
        !manager.areNotificationsEnabled() -> MissingAccess.Notifications
        manager.getNotificationChannel(ReminderNotifier.CHANNEL_ID)?.importance ==
            NotificationManager.IMPORTANCE_NONE -> MissingAccess.Channel
        !canScheduleRemindersExactly() -> MissingAccess.Exact
        else -> null
    }
}

private fun Context.openAccess(access: MissingAccess) {
    val appUri = "package:$packageName".toUri()
    val intent = when (access) {
        MissingAccess.Notifications -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        MissingAccess.Channel -> Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, ReminderNotifier.CHANNEL_ID)
        MissingAccess.Exact -> {
            if (Build.VERSION.SDK_INT < 31) return
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri)
        }
    }
    try {
        startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
    }
}

// Keep the launchers above onboarding, which is disposed when a backup is restored.
@Composable
internal fun ReminderAccess(scheduler: ReminderScheduler) {
    val context = LocalContext.current
    val restores by scheduler.restoreCount.collectAsStateWithLifecycle()
    var resume by remember { mutableIntStateOf(0) }
    var requested by rememberSaveable(restores) { mutableStateOf(false) }
    var dismissed by rememberSaveable(restores) { mutableStateOf(false) }
    var missing by remember { mutableStateOf(context.missingAccess()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        missing = context.missingAccess()
        if (!it) dismissed = true
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resume++ }
    LaunchedEffect(resume, restores) {
        missing = context.missingAccess()
        if (Build.VERSION.SDK_INT >= 33 && !requested &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) {
            requested = true
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        scheduler.reconcile()
    }
    if (missing == MissingAccess.Exact && !dismissed) {
        NinetyAlertDialog(
            onDismissRequest = { dismissed = true },
            title = { Text(stringResource(R.string.exact_alarm_title)) },
            text = { Text(stringResource(R.string.exact_alarm_hint)) },
            confirmButton = {
                GhostButton(onClick = {
                    dismissed = true
                    context.openAccess(MissingAccess.Exact)
                }) { Text(stringResource(R.string.reminder_settings)) }
            },
            dismissButton = {
                GhostButton(onClick = { dismissed = true }) { Text(stringResource(R.string.reminder_later)) }
            },
        )
    }
}

@Composable
internal fun ReminderAccessRow() {
    val context = LocalContext.current
    var missing by remember { mutableStateOf(context.missingAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { missing = context.missingAccess() }
    missing?.let { access ->
        val label = if (access == MissingAccess.Exact) R.string.allow_exact_alarm else R.string.allow_notifications
        ActionRow(R.drawable.ic_info, stringResource(label), { context.openAccess(access) }, showChevron = true)
    }
}

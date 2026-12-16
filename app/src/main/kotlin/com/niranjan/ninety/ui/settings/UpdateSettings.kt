package com.niranjan.ninety.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.niranjan.ninety.BuildConfig
import com.niranjan.ninety.R
import com.niranjan.ninety.ui.UpdateStatus
import com.niranjan.ninety.ui.Updates
import com.niranjan.ninety.ui.designsystem.*

@Composable
internal fun UpdateSettings(updates: Updates) {
    SectionLabel(stringResource(R.string.app_updates))
    Column(Modifier.fillMaxWidth().neumorphic(Depth.R3).padding(horizontal = Metrics.gap18).padding(bottom = Metrics.gap16)) {
        SettingSwitch(stringResource(R.string.automatic_updates), updates.automatic, onChange = updates::toggle)
        Text(stringResource(R.string.updates_hint), style = TypeTokens.body, color = LocalPalette.current.mute)
        Spacer(Modifier.height(Metrics.gap12))
        val description = when (updates.status) {
            UpdateStatus.Idle -> stringResource(R.string.update_installed, BuildConfig.VERSION_NAME)
            UpdateStatus.Checking -> stringResource(R.string.checking_updates)
            UpdateStatus.Current -> stringResource(R.string.update_current, BuildConfig.VERSION_NAME)
            UpdateStatus.Failed -> stringResource(R.string.update_error)
        }
        ActionRow(R.drawable.ic_download, stringResource(R.string.check_updates),
            { updates.checkForUpdates(requested = true) }, supportingText = description,
            enabled = updates.status != UpdateStatus.Checking)
    }
}

@Composable
internal fun UpdateSheet(updates: Updates) {
    val release = updates.release ?: return
    val handler = LocalUriHandler.current
    val context = LocalContext.current
    fun open(url: String) {
        try {
            handler.openUri(url)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, R.string.browser_error, Toast.LENGTH_SHORT).show()
        }
    }
    SoftSheet(stringResource(R.string.update_available, release.version), updates::dismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
            Text(stringResource(R.string.update_installed, BuildConfig.VERSION_NAME),
                style = TypeTokens.body, color = LocalPalette.current.mute)
            if (release.notes.isNotBlank()) {
                Text(release.notes, style = TypeTokens.body, maxLines = 6, overflow = TextOverflow.Ellipsis)
            }
            if (release.hasApk) {
                Text(stringResource(R.string.update_install), style = TypeTokens.body, color = LocalPalette.current.mute)
                PrimaryAction(stringResource(R.string.download_update), { open(release.download) }, Modifier.fillMaxWidth())
                GhostButton(onClick = { open(release.page) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.release_notes))
                }
            } else {
                PrimaryAction(stringResource(R.string.release_notes), { open(release.page) }, Modifier.fillMaxWidth())
            }
            GhostButton(onClick = updates::dismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.update_later))
            }
        }
    }
}

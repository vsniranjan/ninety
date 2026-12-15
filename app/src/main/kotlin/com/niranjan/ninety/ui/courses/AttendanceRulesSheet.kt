package com.niranjan.ninety.ui.courses

import com.niranjan.ninety.ui.designsystem.Metrics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import com.niranjan.ninety.ui.designsystem.GhostButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.niranjan.ninety.R
import com.niranjan.ninety.ui.designsystem.LabelText
import com.niranjan.ninety.ui.designsystem.NinetyDimensions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AttendanceRulesSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = NinetyDimensions.sheet,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = Metrics.zero,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = Metrics.gap24, end = Metrics.gap24, bottom = Metrics.gap16),
            verticalArrangement = Arrangement.spacedBy(Metrics.gap12),
        ) {
            Text(stringResource(R.string.attendance_minimum), style = MaterialTheme.typography.labelLarge)
            LabelText(stringResource(R.string.attendance_rules_title), style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() })
            for (paragraph in listOf(R.string.attendance_rules_credit, R.string.attendance_rules_exclusions,
                R.string.attendance_rules_allowance)) {
                Text(stringResource(paragraph), style = MaterialTheme.typography.bodyMedium)
            }
            GhostButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End).heightIn(min = Metrics.target)) {
                Text(stringResource(R.string.done))
            }
        }
    }
}

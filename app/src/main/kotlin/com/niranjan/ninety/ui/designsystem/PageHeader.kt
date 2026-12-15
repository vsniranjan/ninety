package com.niranjan.ninety.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

@Composable
internal fun ScreenHeading(title: String, detail: String? = null,
    detailAction: @Composable (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = NinetyDimensions.gutter, bottom = NinetyDimensions.content),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NinetyDimensions.small)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NinetyDimensions.tight)) {
            LabelText(title, style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() })
            if (!detail.isNullOrBlank()) {
                if (detailAction == null) {
                    Text(detail, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(detail, modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        detailAction()
                    }
                }
            }
        }
        actions()
    }
}

@Composable
internal fun PageHeader(title: String, detail: String, step: String? = null) {
    ScreenHeading(title, detail) {
        step?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
    }
}

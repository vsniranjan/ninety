package com.niranjan.ninety.ui.setup

import com.niranjan.ninety.ui.designsystem.TypeTokens
import com.niranjan.ninety.ui.designsystem.Motion
import com.niranjan.ninety.ui.designsystem.Metrics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.niranjan.ninety.R

/** Setup uses the same period-marker language as the attendance screens. */
@Composable
internal fun SetupProgress(step: Int) {
    val description = stringResource(R.string.setup_steps, step + 1, 4)
    Row(Modifier.fillMaxWidth().padding(bottom = Metrics.gap8).clearAndSetSemantics {
        progressBarRangeInfo = ProgressBarRangeInfo((step + 1).toFloat(), 0f..4f)
        stateDescription = description
    }, horizontalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
        repeat(4) { index ->
            val color by animateColorAsState(
                if (index <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                tween(Motion.base), label = "Setup progress")
            Box(Modifier.weight(1f).height(Metrics.gap4).background(color, RoundedCornerShape(Metrics.focusWidth)))
        }
    }
}

@Composable
internal fun SetupIntroduction(step: Int, isFirstSemester: Boolean) {
    val title = when (step) {
        0 -> if (isFirstSemester) R.string.setup_welcome_title else R.string.setup_semester_title
        1 -> R.string.setup_courses_title
        2 -> R.string.setup_timetable_title
        else -> R.string.setup_ready_title
    }
    Text(stringResource(title), style = TypeTokens.title,
        modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(Metrics.gap20))
}

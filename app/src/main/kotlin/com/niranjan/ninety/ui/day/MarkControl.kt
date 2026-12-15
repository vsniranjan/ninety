package com.niranjan.ninety.ui.day

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import com.niranjan.ninety.ui.designsystem.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.niranjan.ninety.R
import com.niranjan.ninety.domain.AttendanceOutcome

@Composable
internal fun MarkControl(
    outcome: AttendanceOutcome,
    enabled: Boolean,
    compact: Boolean,
    tag: String,
    presentAction: String,
    absentAction: String,
    onMark: (AttendanceOutcome) -> Unit,
) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Metrics.gap14)) {
        MarkSegment(
            R.drawable.ic_check, presentAction, "${tag}_present",
            outcome == AttendanceOutcome.PRESENT, enabled, compact,
        ) { onMark(AttendanceOutcome.PRESENT) }
        MarkSegment(
            R.drawable.ic_close, absentAction, "${tag}_absent",
            outcome == AttendanceOutcome.ABSENT, enabled, compact,
        ) { onMark(AttendanceOutcome.ABSENT) }
    }
}

@Composable
private fun MarkSegment(
    icon: Int,
    action: String,
    tag: String,
    selected: Boolean,
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    val accent = if (icon == R.drawable.ic_check) palette.accent else palette.warn
    val spec = tween<androidx.compose.ui.graphics.Color>(if (LocalReducedMotion.current) Motion.reducedFade else Motion.fast)
    val fill by animateColorAsState(if (selected) accent else accent.copy(alpha = .18f).compositeOver(palette.shadowLight),
        spec, label = "Attendance fill")
    val tint by animateColorAsState(if (selected) palette.bg else accent, spec, label = "Attendance icon")
    val size = if (compact) SizeTokens.calendarNumber else SizeTokens.attendButton
    Box(Modifier.sizeIn(minWidth = SizeTokens.touchMin, minHeight = SizeTokens.touchMin).size(size).testTag(tag).semantics { contentDescription = action }
        .softClick(if (selected) Depth.I2 else Depth.R1, enabled = enabled, selectedState = selected,
            feedback = null, action = onClick).background(fill, CircleShape), contentAlignment = Alignment.Center) {
        val reduced = LocalReducedMotion.current
        val draw = remember { androidx.compose.animation.core.Animatable(1f) }
        var previous by remember { mutableStateOf(selected) }
        LaunchedEffect(selected) {
            if (selected && !previous && !reduced) {
                draw.snapTo(0f)
                draw.animateTo(1f, androidx.compose.animation.core.tween(Motion.base, delayMillis = Motion.glyphDelay, easing = Motion.decelerate))
            } else draw.snapTo(1f)
            previous = selected
        }
        androidx.compose.foundation.Canvas(Modifier.size(Metrics.gap22)) {
            val unit = this.size.width / 24
            fun line(x: Float, y: Float, endX: Float, endY: Float, fraction: Float) {
                if (fraction <= 0) return
                val part = fraction.coerceAtMost(1f)
                drawLine(tint, androidx.compose.ui.geometry.Offset(x * unit, y * unit),
                    androidx.compose.ui.geometry.Offset((x + (endX - x) * part) * unit, (y + (endY - y) * part) * unit),
                    strokeWidth = Metrics.iconStroke * unit, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
            if (icon == R.drawable.ic_check) {
                line(5f, 12.5f, 9.5f, 17f, draw.value * 3)
                line(9.5f, 17f, 19f, 7.5f, (draw.value * 3 - 1) / 2)
            } else {
                line(6f, 6f, 18f, 18f, draw.value * 2)
                line(18f, 6f, 6f, 18f, draw.value * 2 - 1)
            }
        }
    }
}

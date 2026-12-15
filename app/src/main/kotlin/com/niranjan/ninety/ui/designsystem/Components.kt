package com.niranjan.ninety.ui.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.*
import com.niranjan.ninety.ui.designsystem.*
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.niranjan.ninety.ui.designsystem.GhostButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import com.niranjan.ninety.R
import com.niranjan.ninety.domain.AttendanceOutcome
import java.time.LocalDate

@Composable
fun NinetyCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit) {
    val shape = NinetyDimensions.panel
    Column(if (onClick == null) modifier.neumorphic(Depth.R3, shape)
        else modifier.softClick(Depth.R2, shape, action = onClick)) { content() }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    LabelText(text, style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier)
}

private data class ChipStyle(val background: androidx.compose.ui.graphics.Color,
    val foreground: androidx.compose.ui.graphics.Color, val label: String)

@Composable
private fun chipStyle(outcome: AttendanceOutcome): ChipStyle {
    val scheme = MaterialTheme.colorScheme
    return when (outcome) {
        AttendanceOutcome.PRESENT -> ChipStyle(scheme.primaryContainer, scheme.onPrimaryContainer, stringResource(R.string.present))
        AttendanceOutcome.ABSENT -> ChipStyle(scheme.errorContainer, scheme.onErrorContainer, stringResource(R.string.absent))
        AttendanceOutcome.DUTY_LEAVE -> ChipStyle(scheme.primaryContainer, scheme.onPrimaryContainer,
            stringResource(R.string.duty_leave))
        AttendanceOutcome.UNRECORDED -> ChipStyle(scheme.surfaceVariant, scheme.onSurfaceVariant, stringResource(R.string.not_marked))
    }
}

@Composable
fun OutcomeChip(outcome: AttendanceOutcome, modifier: Modifier = Modifier,
    cancelled: Boolean = false, counting: Boolean = true, periodLabel: String? = null) {
    val style = when {
        cancelled -> ChipStyle(MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant, stringResource(R.string.not_held))
        !counting -> ChipStyle(MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant, stringResource(R.string.does_not_count))
        else -> chipStyle(outcome)
    }
    val icon = when {
        cancelled -> R.drawable.ic_close
        !counting -> R.drawable.ic_minus
        else -> when (outcome) {
            AttendanceOutcome.PRESENT -> R.drawable.ic_check
            AttendanceOutcome.ABSENT -> R.drawable.ic_close
            AttendanceOutcome.DUTY_LEAVE -> R.drawable.ic_leave
            AttendanceOutcome.UNRECORDED -> R.drawable.ic_minus
        }
    }
    val showLabel = cancelled || !counting || when (outcome) {
        AttendanceOutcome.PRESENT, AttendanceOutcome.ABSENT -> false
        AttendanceOutcome.UNRECORDED -> periodLabel == null
        AttendanceOutcome.DUTY_LEAVE -> true
    }
    Box(
        modifier = when {
            periodLabel != null -> modifier.clearAndSetSemantics { contentDescription = "$periodLabel, ${style.label}" }
            showLabel -> modifier
            else -> modifier.semantics { contentDescription = style.label }
        }.neumorphic(Depth.I2, CircleShape)) {
        val pad = if (periodLabel == null) NinetyDimensions.small else Metrics.gap6
        Row(Modifier.padding(horizontal = pad, vertical = Metrics.gap6), verticalAlignment = Alignment.CenterVertically) {
            if (periodLabel != null) Text(periodLabel, style = MaterialTheme.typography.labelSmall,
                color = style.foreground, modifier = Modifier.padding(end = Metrics.gap4))
            Icon(painterResource(icon), contentDescription = null,
                tint = style.foreground, modifier = Modifier.size(if (periodLabel == null) Metrics.gap18 else Metrics.gap16))
            if (showLabel) {
                Text(style.label, style = MaterialTheme.typography.labelSmall, color = style.foreground,
                    modifier = Modifier.padding(start = Metrics.gap4))
            }
        }
    }
}

@Composable
fun AttendanceBar(credited: Long, conducted: Long, modifier: Modifier = Modifier) {
    val fraction = if (conducted <= 0) 0f else (credited.toFloat() / conducted).coerceIn(0f, 1f)
    val meets = conducted > 0 && 10 * credited >= 9 * conducted
    var shown by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val bar = remember { androidx.compose.animation.core.Animatable(if (shown) fraction else 0f) }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(fraction, reduced) {
        val duration = if (shown) Motion.slow else Motion.bar
        shown = true
        if (reduced) bar.snapTo(fraction)
        else bar.animateTo(fraction, tween(duration, easing = Motion.decelerate))
    }
    val progress = bar.value
    Box(modifier.fillMaxWidth().height(SizeTokens.bar).neumorphic(Depth.I1, CircleShape)) {
        Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(
            if (meets) LocalPalette.current.accent else LocalPalette.current.warn, CircleShape))
    }
}

@Composable
fun EmptyState(title: String, modifier: Modifier = Modifier, tag: String = "empty",
    actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = Metrics.travel),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Metrics.gap10)) {
        Box(Modifier.size(Metrics.emptyIcon).neumorphic(Depth.R2, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_courses), null, Modifier.size(Metrics.emptyGlyph), LocalPalette.current.mute)
        }
        LabelText(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag(tag),
            textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            GhostButton(onClick = onAction, modifier = Modifier.heightIn(min = Metrics.target)) { Text(actionLabel) }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, body: String?, confirm: String, destructive: Boolean = false,
    onConfirm: () -> Unit, onDismiss: () -> Unit) {
    NinetyAlertDialog(onDismissRequest = onDismiss, title = { LabelText(title) },
        text = if (body == null) null else ({ Text(body, style = MaterialTheme.typography.bodyMedium) }),
        confirmButton = {
            GhostButton(onClick = onConfirm, feedback = if (destructive) Haptic.Destructive else Haptic.TapSoft, modifier = Modifier.testTag("confirm_action")) {
                Text(confirm, color = if (destructive) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { GhostButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } })
}

/** Modal date picker returning a LocalDate; keeps text input out of forms. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NinetyDatePicker(initial: LocalDate, onPicked: (LocalDate) -> Unit, onDismiss: () -> Unit,
    minDate: LocalDate? = null, maxDate: LocalDate? = null) {
    val initialDate = when {
        minDate != null && initial < minDate -> minDate
        maxDate != null && initial > maxDate -> maxDate
        else -> initial
    }
    DateWheel(initialDate, minDate, maxDate, onDismiss, onPicked)
}

@Composable
fun FieldButton(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    tag: String? = null) {
    Column(modifier.semantics { contentDescription = "$label: $value" }
        .then(if (tag != null) Modifier.testTag(tag) else Modifier)) {
        Text(label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        GhostButton(onClick = onClick, modifier = Modifier.padding(top = Metrics.focusWidth)) {
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Choices keep their natural label widths and wrap as whole controls at large text sizes. */
@Composable
fun ChoiceRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit,
    modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Metrics.gap8),
        verticalArrangement = Arrangement.spacedBy(Metrics.gap4)) {
        options.forEach { (value, label) ->
            NinetyChoiceChip(selected = selected == value, onClick = { onSelect(value) },
                label = { Text(label) }, modifier = Modifier.heightIn(min = Metrics.target))
        }
    }
}


/** A labelled action with enough room for the label to wrap on compact screens. */
@Composable
internal fun ActionRow(@DrawableRes icon: Int, label: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, showChevron: Boolean = false, supportingText: String? = null,
    enabled: Boolean = true, feedback: Haptic = Haptic.TapSoft) {
    Row(modifier.fillMaxWidth().heightIn(min = Metrics.target)
        .softClick(Depth.R1, NinetyDimensions.panel, enabled, feedback = feedback, action = onClick)
        .padding(horizontal = NinetyDimensions.small, vertical = NinetyDimensions.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Metrics.gap12)) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(Metrics.gap22),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant)
            if (supportingText != null) Text(supportingText, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showChevron) {
            Icon(painterResource(R.drawable.ic_forward), contentDescription = null,
                modifier = Modifier.size(Metrics.gap18), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionIcon(@DrawableRes icon: Int, label: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface, feedback: Haptic? = Haptic.TapSoft) {
    Box(modifier.size(SizeTokens.iconButton).softClick(enabled = enabled, feedback = feedback, action = onClick),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), label, Modifier.size(Metrics.gap22), tint)
    }
}

@Composable
internal fun PrimaryAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    @DrawableRes icon: Int = R.drawable.ic_check, enabled: Boolean = true, feedback: Haptic = Haptic.TapSoft) {
    GhostButton(onClick = onClick, enabled = enabled, feedback = feedback, modifier = modifier.heightIn(min = Metrics.button)) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(Metrics.gap20))
        Spacer(Modifier.width(NinetyDimensions.small))
        LabelText(text, textAlign = TextAlign.Center)
    }
}

/** A marker per eligible period; count and semantics remain exact on large schedules. */
@Composable
fun PeriodProgress(recorded: Int, total: Int, modifier: Modifier = Modifier,
    description: String = pluralStringResource(R.plurals.period_progress, total, recorded, total)) {
    FlowRow(modifier.fillMaxWidth().semantics {
        progressBarRangeInfo = ProgressBarRangeInfo(recorded.toFloat(), 0f..total.coerceAtLeast(1).toFloat())
        stateDescription = description
    }, horizontalArrangement = Arrangement.spacedBy(Metrics.gap8)) {
        val visible = total.coerceAtLeast(1)
        repeat(visible) { index ->
            val filled = (index + 1).toFloat() / visible <= recorded.toFloat() / total.coerceAtLeast(1)
            val color by animateColorAsState(if (filled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant, tween(Motion.base), label = "Period marker")
            val scale by androidx.compose.animation.core.animateFloatAsState(if (filled) 1f else .6f,
                tween(Motion.base, easing = Motion.spring))
            Box(Modifier.size(SizeTokens.dot).graphicsLayer {
                scaleX = if (filled) scale else 1f
                scaleY = scaleX
            }.background(color, CircleShape))
        }
    }
}


@Composable
fun SettingSwitch(label: String, checked: Boolean, enabled: Boolean = true, accessory: @Composable (() -> Unit)? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = SizeTokens.listRow),
        verticalAlignment = Alignment.CenterVertically) {
        val toggle = toggleFeedback(onChange)
        Text(label, Modifier.weight(1f).clickable(enabled = enabled) { toggle(!checked) }, style = TypeTokens.bodyStrong)
        accessory?.invoke()
        SoftSwitch(checked, enabled, label, onChange)
    }
}
